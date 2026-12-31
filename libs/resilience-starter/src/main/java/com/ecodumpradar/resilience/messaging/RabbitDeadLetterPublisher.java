package com.ecodumpradar.resilience.messaging;

import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

public class RabbitDeadLetterPublisher {

    private final RabbitTemplate rabbitTemplate;

    public RabbitDeadLetterPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    public void publish(String sourceQueue, Message message) {
        rabbitTemplate.send("", deadLetterQueue(sourceQueue), message);
    }

    public static String deadLetterQueue(Message message) {
        Object sourceQueue = message.getMessageProperties().getConsumerQueue();
        if (sourceQueue == null || sourceQueue.toString().isBlank()) {
            throw new IllegalArgumentException("The failed RabbitMQ message does not identify its source queue");
        }
        return deadLetterQueue(sourceQueue.toString());
    }

    public static String deadLetterQueue(String sourceQueue) {
        return sourceQueue.endsWith(".dlq") ? sourceQueue : sourceQueue + ".dlq";
    }
}
