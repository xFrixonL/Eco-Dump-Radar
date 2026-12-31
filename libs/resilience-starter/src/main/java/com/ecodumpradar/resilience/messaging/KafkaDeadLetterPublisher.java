package com.ecodumpradar.resilience.messaging;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.support.SendResult;

import java.util.concurrent.CompletableFuture;

public final class KafkaDeadLetterPublisher {

    private KafkaDeadLetterPublisher() {}

    public static <K, V> CompletableFuture<SendResult<K, V>> publish(
            KafkaTemplate<K, V> kafkaTemplate,
            String sourceTopic,
            K key,
            V value
    ) {
        return kafkaTemplate.send(deadLetterTopic(sourceTopic), key, value);
    }

    public static String deadLetterTopic(String sourceTopic) {
        return sourceTopic.endsWith(".dlt") ? sourceTopic : sourceTopic + ".dlt";
    }
}
