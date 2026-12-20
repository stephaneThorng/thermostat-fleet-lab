package com.lab;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.mariadb.MariaDBContainer;
import org.testcontainers.rabbitmq.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;
import org.testcontainers.utility.MountableFile;

/**
 * Real MariaDB, RabbitMQ and thermostat gateway simulator for integration tests and {@code spring-boot:test-run}, at
 * the same versions as the Compose file.
 */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfiguration {

    private static final int WIREMOCK_PORT = 8080;

    @Bean
    @ServiceConnection
    MariaDBContainer mariaDbContainer() {
        return new MariaDBContainer(DockerImageName.parse("mariadb:11.8"));
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbitContainer() {
        return new RabbitMQContainer(DockerImageName.parse("rabbitmq:4-management"));
    }

    /** WireMock with the mappings of gateway-simulator/: the last digit of a serial number picks the answer. */
    @Bean
    GenericContainer<?> gatewaySimulatorContainer() {
        return new GenericContainer<>(DockerImageName.parse("wiremock/wiremock:3.13.3"))
                .withExposedPorts(WIREMOCK_PORT)
                .withCopyFileToContainer(
                        MountableFile.forHostPath("gateway-simulator/mappings"), "/home/wiremock/mappings")
                .waitingFor(Wait.forHttp("/__admin/health").forStatusCode(200));
    }

    @Bean
    DynamicPropertyRegistrar gatewaySimulatorProperties(GenericContainer<?> gatewaySimulatorContainer) {
        return registry -> registry.add(
                "lab.fleet.gateway.base-url",
                () -> "http://" + gatewaySimulatorContainer.getHost() + ":"
                        + gatewaySimulatorContainer.getMappedPort(WIREMOCK_PORT));
    }
}
