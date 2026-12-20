package com.lab.fleet.adapter.out.gateway;

import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceGatewayPort;
import com.lab.fleet.domain.port.DeviceStatusUnavailable;
import com.lab.fleet.domain.port.GatewayUnavailable;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import java.net.http.HttpClient;
import java.time.Duration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Asks the thermostat gateway over HTTP (OPER-001). Every call has a connect and a read timeout. A circuit breaker
 * stops calling a gateway that fails on most calls, instead of waiting for a timeout on each of thousands of devices.
 * No retry here: the synchronization runs again a minute later, and retrying would only make one run longer.
 */
@Component
class HttpDeviceGateway implements DeviceGatewayPort {

    /**
     * Opens when half of the last 20 calls failed (counted after 10 calls): the gateway is then not called for 30 s,
     * then 3 trial calls decide whether it closes again. Only gateway failures count: no answer in time, a refused
     * connection, a 5xx. A 4xx is about one device, not about the gateway.
     */
    private static final CircuitBreakerConfig CIRCUIT_BREAKER = CircuitBreakerConfig.custom()
            .slidingWindowType(CircuitBreakerConfig.SlidingWindowType.COUNT_BASED)
            .slidingWindowSize(20)
            .minimumNumberOfCalls(10)
            .failureRateThreshold(50)
            .waitDurationInOpenState(Duration.ofSeconds(30))
            .permittedNumberOfCallsInHalfOpenState(3)
            .recordExceptions(ResourceAccessException.class, HttpServerErrorException.class)
            .build();

    private final RestClient restClient;
    private final CircuitBreaker circuitBreaker = CircuitBreaker.of("device-gateway", CIRCUIT_BREAKER);

    /** The builder from Spring Boot carries the observation: the call is timed and the trace goes to the gateway. */
    HttpDeviceGateway(RestClient.Builder restClientBuilder, DeviceGatewayProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(properties.connectTimeout())
                .build();
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());
        this.restClient = restClientBuilder
                .baseUrl(properties.baseUrl())
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public DeviceStatus statusOf(SerialNumber serialNumber) {
        try {
            return circuitBreaker.executeSupplier(() -> askStatus(serialNumber));
        } catch (CallNotPermittedException circuitOpen) {
            throw new GatewayUnavailable(circuitOpen);
        } catch (RestClientException | IllegalArgumentException noUsableAnswer) {
            throw new DeviceStatusUnavailable(serialNumber, noUsableAnswer);
        }
    }

    /** @throws IllegalArgumentException when the body has no status, or one this application does not know */
    private DeviceStatus askStatus(SerialNumber serialNumber) {
        StatusResponse response = restClient
                .get()
                .uri("/devices/{serialNumber}/status", serialNumber.value())
                .retrieve()
                .body(StatusResponse.class);
        if (response == null || response.status() == null) {
            throw new IllegalArgumentException("no status in the gateway's answer");
        }
        return DeviceStatus.valueOf(response.status());
    }
}
