package com.lab.fleet.adapter.out.gateway;

import java.net.URI;
import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the thermostat gateway client ({@code lab.fleet.gateway}).
 *
 * @param baseUrl where the gateway answers
 * @param connectTimeout how long to wait for a connection (OPER-001)
 * @param readTimeout how long to wait for an answer once connected (OPER-001)
 */
@ConfigurationProperties("lab.fleet.gateway")
record DeviceGatewayProperties(URI baseUrl, Duration connectTimeout, Duration readTimeout) {

    DeviceGatewayProperties {
        Objects.requireNonNull(baseUrl, "lab.fleet.gateway.base-url is required");
        Objects.requireNonNull(connectTimeout, "lab.fleet.gateway.connect-timeout is required");
        Objects.requireNonNull(readTimeout, "lab.fleet.gateway.read-timeout is required");
    }
}
