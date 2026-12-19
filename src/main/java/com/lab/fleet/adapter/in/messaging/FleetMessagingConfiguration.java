package com.lab.fleet.adapter.in.messaging;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The queue Fleet reads InstallationCompleted from, and its dead letter queue. A message rejected after its attempts
 * (spring.rabbitmq.listener.simple.retry) goes to the DLQ instead of looping.
 */
@Configuration(proxyBeanMethods = false)
class FleetMessagingConfiguration {

    /** The exchange the outbox relay publishes to: a published contract, like the routing key. */
    static final String EVENTS_EXCHANGE = "lab.events";

    static final String INSTALLATION_COMPLETED_QUEUE = "fleet.installation-completed";
    static final String INSTALLATION_COMPLETED_DLQ = "fleet.installation-completed.dlq";

    @Bean
    Queue installationCompletedQueue() {
        return QueueBuilder.durable(INSTALLATION_COMPLETED_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(INSTALLATION_COMPLETED_DLQ)
                .build();
    }

    @Bean
    Queue installationCompletedDeadLetterQueue() {
        return QueueBuilder.durable(INSTALLATION_COMPLETED_DLQ).build();
    }

    @Bean
    Binding installationCompletedBinding(Queue installationCompletedQueue) {
        return BindingBuilder.bind(installationCompletedQueue)
                .to(new TopicExchange(EVENTS_EXCHANGE))
                .with(InstallationCompletedMessage.EVENT_TYPE);
    }
}
