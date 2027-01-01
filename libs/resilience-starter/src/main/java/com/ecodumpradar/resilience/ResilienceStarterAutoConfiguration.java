package com.ecodumpradar.resilience;

import com.ecodumpradar.resilience.messaging.KafkaDeadLetterPublisher;
import com.ecodumpradar.resilience.messaging.RabbitDeadLetterPublisher;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.core.IntervalFunction;
import io.github.resilience4j.retry.RetryConfig;
import io.github.resilience4j.retry.RetryRegistry;
import io.github.resilience4j.springboot3.circuitbreaker.autoconfigure.CircuitBreakerAutoConfiguration;
import io.github.resilience4j.springboot3.retry.autoconfigure.RetryAutoConfiguration;
import io.github.resilience4j.springboot3.timelimiter.autoconfigure.TimeLimiterAutoConfiguration;
import io.github.resilience4j.timelimiter.TimeLimiterConfig;
import io.github.resilience4j.timelimiter.TimeLimiterRegistry;
import org.springframework.amqp.rabbit.config.RetryInterceptorBuilder;
import org.springframework.amqp.rabbit.retry.MessageRecoverer;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.support.ExponentialBackOffWithMaxRetries;
import org.apache.kafka.common.TopicPartition;
import org.springframework.retry.interceptor.RetryOperationsInterceptor;

import java.time.Duration;

@AutoConfiguration(before = {
        CircuitBreakerAutoConfiguration.class,
        RetryAutoConfiguration.class,
        TimeLimiterAutoConfiguration.class
})
public class ResilienceStarterAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public CircuitBreakerRegistry resilienceStarterCircuitBreakerRegistry() {
        CircuitBreakerConfig config = CircuitBreakerConfig.custom()
                .failureRateThreshold(50)
                .waitDurationInOpenState(Duration.ofSeconds(10))
                .build();
        CircuitBreakerRegistry registry = CircuitBreakerRegistry.ofDefaults();
        registry.circuitBreaker(ResilienceProfiles.SYNC_EXTERNAL_API, config);
        registry.circuitBreaker(ResilienceProfiles.SYNC_INTERNAL_RPC, config);
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public TimeLimiterRegistry resilienceStarterTimeLimiterRegistry() {
        TimeLimiterConfig config = TimeLimiterConfig.custom()
                .timeoutDuration(Duration.ofSeconds(4))
                .cancelRunningFuture(true)
                .build();
        TimeLimiterRegistry registry = TimeLimiterRegistry.ofDefaults();
        registry.timeLimiter(ResilienceProfiles.SYNC_EXTERNAL_API, config);
        registry.timeLimiter(ResilienceProfiles.SYNC_INTERNAL_RPC, config);
        return registry;
    }

    @Bean
    @ConditionalOnMissingBean
    public RetryRegistry resilienceStarterRetryRegistry() {
        RetryConfig synchronousConfig = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialRandomBackoff(250, 2.0, 0.5))
                .build();
        RetryConfig asynchronousConfig = RetryConfig.custom()
                .maxAttempts(3)
                .intervalFunction(IntervalFunction.ofExponentialBackoff(250, 2.0))
                .build();

        RetryRegistry registry = RetryRegistry.ofDefaults();
        registry.retry(ResilienceProfiles.SYNC_EXTERNAL_API, synchronousConfig);
        registry.retry(ResilienceProfiles.SYNC_INTERNAL_RPC, synchronousConfig);
        registry.retry(ResilienceProfiles.ASYNC_BROKER_CONSUMER, asynchronousConfig);
        return registry;
    }

    @Bean
    @ConditionalOnBean(RabbitTemplate.class)
    @ConditionalOnMissingBean(name = "asyncBrokerConsumerRabbitRetryInterceptor")
    public RetryOperationsInterceptor asyncBrokerConsumerRabbitRetryInterceptor(
            RabbitTemplate rabbitTemplate) {
        MessageRecoverer recoverer = (message, cause) ->
                rabbitTemplate.send("", RabbitDeadLetterPublisher.deadLetterQueue(message), message);
        return RetryInterceptorBuilder.stateless()
                .maxAttempts(3)
                .backOffOptions(250, 2.0, 4000)
                .recoverer(recoverer)
                .build();
    }

    @Bean
    @ConditionalOnBean(KafkaTemplate.class)
    @ConditionalOnMissingBean(name = "asyncBrokerConsumerKafkaErrorHandler")
    public DefaultErrorHandler asyncBrokerConsumerKafkaErrorHandler(
            KafkaTemplate<?, ?> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, exception) -> new TopicPartition(
                        KafkaDeadLetterPublisher.deadLetterTopic(record.topic()),
                        record.partition()
                )
        );
        ExponentialBackOffWithMaxRetries backOff = new ExponentialBackOffWithMaxRetries(3);
        backOff.setInitialInterval(250);
        backOff.setMultiplier(2.0);
        backOff.setMaxInterval(4000);
        return new DefaultErrorHandler(recoverer, backOff);
    }

    @Bean
    @ConditionalOnBean(RabbitTemplate.class)
    @ConditionalOnMissingBean
    public RabbitDeadLetterPublisher rabbitDeadLetterPublisher(RabbitTemplate rabbitTemplate) {
        return new RabbitDeadLetterPublisher(rabbitTemplate);
    }
}
