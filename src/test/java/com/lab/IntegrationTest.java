package com.lab;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.micrometer.metrics.test.autoconfigure.AutoConfigureMetrics;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * One Spring context for the integration tests, against real MariaDB, RabbitMQ and gateway simulator. The scheduled
 * outbox relay and status synchronization are off: tests that need them call them, so that they never take a message
 * or change a device from under another test. Tracing and the Prometheus endpoint are on, as in production (Spring
 * Boot turns both off in tests by default), so that tests see the traceId the logs carry and the metrics Prometheus
 * scrapes.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(TestcontainersConfiguration.class)
@AutoConfigureTracing
@AutoConfigureMetrics
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {"lab.outbox.relay.enabled=false", "lab.fleet.status-sync.cron=-"})
public @interface IntegrationTest {}
