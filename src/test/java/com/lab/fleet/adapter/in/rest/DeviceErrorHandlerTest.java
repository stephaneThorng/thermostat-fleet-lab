package com.lab.fleet.adapter.in.rest;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import org.junit.jupiter.api.Test;

/** The refusal counters exist from startup, at 0: otherwise Prometheus misses the first refusal of each reason. */
class DeviceErrorHandlerTest {

    @Test
    void shouldPublishEveryRefusalReasonFromStartup() {
        MeterRegistry registry = new SimpleMeterRegistry();

        new DeviceErrorHandler(Clock.systemUTC(), registry);

        assertThat(registry.find("lab.setpoint.commands.refused").counters())
                .extracting(counter -> counter.getId().getTag("reason"))
                .containsExactlyInAnyOrder("command-too-soon", "device-offline");
    }
}
