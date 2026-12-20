package com.lab.fleet.adapter.out.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceStatusUnavailable;
import com.lab.fleet.domain.port.GatewayUnavailable;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.client.RestClient;

/**
 * The adapter against the WireMock gateway simulator, whose answer depends on the last digit of the serial number
 * (gateway-simulator/README.md). A new adapter per test: each one starts with its circuit breaker closed.
 */
@IntegrationTest
class HttpDeviceGatewayTest {

    @Autowired
    private RestClient.Builder restClientBuilder;

    @Autowired
    private DeviceGatewayProperties properties;

    private HttpDeviceGateway gateway;

    @BeforeEach
    void newGateway() {
        gateway = new HttpDeviceGateway(restClientBuilder, properties);
    }

    @Test
    void shouldReadAnOnlineDevice() {
        assertThat(gateway.statusOf(new SerialNumber("VT-00001234"))).isEqualTo(DeviceStatus.ONLINE);
    }

    @Test
    void shouldReadAnOfflineDevice() {
        assertThat(gateway.statusOf(new SerialNumber("VT-00001230"))).isEqualTo(DeviceStatus.OFFLINE);
    }

    @Test
    void shouldReportAnErrorOfTheGatewayForThatDevice() {
        SerialNumber serialNumber = new SerialNumber("VT-00001239");

        assertThatThrownBy(() -> gateway.statusOf(serialNumber))
                .isInstanceOfSatisfying(
                        DeviceStatusUnavailable.class,
                        unavailable -> assertThat(unavailable.serialNumber()).isEqualTo(serialNumber))
                .hasMessageContaining("VT-00001239")
                .cause()
                .hasMessageContaining("503");
    }

    /** The simulator answers after 5 s: the read timeout (2 s) gives up long before. */
    @Test
    void shouldGiveUpOnASlowAnswerAfterTheReadTimeout() {
        Instant start = Instant.now();

        assertThatThrownBy(() -> gateway.statusOf(new SerialNumber("VT-00001238")))
                .isInstanceOf(DeviceStatusUnavailable.class);

        assertThat(Duration.between(start, Instant.now())).isLessThan(Duration.ofSeconds(4));
    }

    /** After 10 failures out of 10 calls, the gateway is no longer called, even for a device it would answer. */
    @Test
    void shouldStopCallingAGatewayThatKeepsFailing() {
        for (int call = 1; call <= 10; call++) {
            assertThatThrownBy(() -> gateway.statusOf(new SerialNumber("VT-00001239")))
                    .isInstanceOf(DeviceStatusUnavailable.class);
        }

        assertThatThrownBy(() -> gateway.statusOf(new SerialNumber("VT-00001234")))
                .isInstanceOf(GatewayUnavailable.class);
    }
}
