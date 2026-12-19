package com.lab;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.micrometer.tracing.test.autoconfigure.AutoConfigureTracing;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;

/**
 * One Spring context for the integration tests, against real MariaDB and RabbitMQ. The scheduled outbox relay is off:
 * tests that need it call OutboxRelay themselves, so it never takes a message from under another test. Tracing is on, as
 * in production (Spring Boot turns it off in tests by default), so that tests see the traceId the logs carry.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Import(TestcontainersConfiguration.class)
@AutoConfigureTracing
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "lab.outbox.relay.enabled=false")
public @interface IntegrationTest {}
