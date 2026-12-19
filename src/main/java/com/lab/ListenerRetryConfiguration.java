package com.lab;

import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.boot.rabbitmq.autoconfigure.RabbitListenerRetrySettingsCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Retries a failed message only when another attempt could succeed. A listener that throws
 * AmqpRejectAndDontRequeueException (a business refusal, a malformed message) says it never will: the message goes
 * straight to the dead letter queue. The number of attempts is in spring.rabbitmq.listener.simple.retry.
 */
@Configuration(proxyBeanMethods = false)
class ListenerRetryConfiguration {

    @Bean
    RabbitListenerRetrySettingsCustomizer retryOnlyWhatCanSucceed() {
        return settings -> settings.setExceptionPredicate(ListenerRetryConfiguration::canSucceedOnRetry);
    }

    /** The container wraps what the listener throws: look through the causes. */
    private static boolean canSucceedOnRetry(Throwable failure) {
        for (Throwable cause = failure; cause != null; cause = cause.getCause()) {
            if (cause instanceof AmqpRejectAndDontRequeueException) {
                return false;
            }
        }
        return true;
    }
}
