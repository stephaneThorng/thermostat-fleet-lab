package com.lab.fleet.adapter.in.messaging;

import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * The queue that feeds the device_summary read model (US6) with the Fleet events, and its dead letter queue. One queue
 * for the three events: the view is one consumer, and RabbitMQ keeps the order of the messages within a queue.
 */
@Configuration(proxyBeanMethods = false)
class DeviceSummaryMessagingConfiguration {

    static final String DEVICE_SUMMARY_QUEUE = "fleet.device-summary";
    static final String DEVICE_SUMMARY_DLQ = "fleet.device-summary.dlq";

    @Bean
    Declarables deviceSummaryQueues() {
        Queue queue = QueueBuilder.durable(DEVICE_SUMMARY_QUEUE)
                .deadLetterExchange("")
                .deadLetterRoutingKey(DEVICE_SUMMARY_DLQ)
                .build();
        TopicExchange events = new TopicExchange(FleetMessagingConfiguration.EVENTS_EXCHANGE);
        return new Declarables(
                queue,
                QueueBuilder.durable(DEVICE_SUMMARY_DLQ).build(),
                BindingBuilder.bind(queue).to(events).with(DeviceActivatedMessage.EVENT_TYPE),
                BindingBuilder.bind(queue).to(events).with(SetpointChangedMessage.EVENT_TYPE),
                BindingBuilder.bind(queue).to(events).with(DeviceStatusChangedMessage.EVENT_TYPE));
    }
}
