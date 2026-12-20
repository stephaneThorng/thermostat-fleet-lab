package com.lab.fleet.adapter.out.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

/** The read model against a real MariaDB: writes safe to apply twice, late or out of order; reads by customer. */
@IntegrationTest
class JdbcDeviceSummaryRepositoryTest {

    private static final CustomerId CUSTOMER_ID = new CustomerId(UUID.randomUUID());
    private static final Temperature WARMER = new Temperature(new BigDecimal("21.5"));
    private static final Instant ACTIVATED_AT = Instant.parse("2026-12-22T18:00:00.123456Z");

    @Autowired
    private DeviceSummaryPort summaries;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTheView() {
        jdbc.update("DELETE FROM device_summary");
    }

    @Test
    void shouldListTheDevicesOfOneCustomerOnly() {
        DeviceSummary ours = summary(CUSTOMER_ID, "VT-00001234");
        summaries.add(ours, ACTIVATED_AT);
        summaries.add(summary(new CustomerId(UUID.randomUUID()), "VT-00005678"), ACTIVATED_AT);

        assertThat(summaries.findByCustomer(CUSTOMER_ID)).containsExactly(ours);
    }

    @Test
    void shouldAddADeviceOnceWhenItsActivationIsDeliveredTwice() {
        DeviceSummary summary = summary(CUSTOMER_ID, "VT-00001234");

        summaries.add(summary, ACTIVATED_AT);
        summaries.add(summary, ACTIVATED_AT);

        assertThat(summaries.findByCustomer(CUSTOMER_ID)).containsExactly(summary);
    }

    @Test
    void shouldApplyANewerChangeAndIgnoreAnOlderOne() {
        DeviceSummary summary = summary(CUSTOMER_ID, "VT-00001234");
        summaries.add(summary, ACTIVATED_AT);

        summaries.updateStatus(summary.deviceId(), DeviceStatus.OFFLINE, ACTIVATED_AT.plusSeconds(60));
        summaries.updateStatus(summary.deviceId(), DeviceStatus.ONLINE, ACTIVATED_AT.plusSeconds(30));
        summaries.updateSetpoint(summary.deviceId(), WARMER, ACTIVATED_AT.plusSeconds(10));

        DeviceSummary read = summaries.findByCustomer(CUSTOMER_ID).getFirst();
        assertThat(read.status()).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(read.setpoint()).isEqualTo(WARMER);
    }

    /** The status changed after activation, but its event came first: the activation must not undo it. */
    @Test
    void shouldKeepAChangeThatArrivedBeforeTheActivation() {
        DeviceSummary summary = summary(CUSTOMER_ID, "VT-00001234");

        summaries.updateStatus(summary.deviceId(), DeviceStatus.OFFLINE, ACTIVATED_AT.plusSeconds(60));
        assertThat(summaries.findByCustomer(CUSTOMER_ID)).isEmpty();
        summaries.add(summary, ACTIVATED_AT);

        DeviceSummary read = summaries.findByCustomer(CUSTOMER_ID).getFirst();
        assertThat(read.status()).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(read.setpoint()).isEqualTo(Temperature.DEFAULT_SETPOINT);
    }

    private static DeviceSummary summary(CustomerId customerId, String serialNumber) {
        return new DeviceSummary(
                DeviceId.generate(),
                customerId,
                new SerialNumber(serialNumber),
                DeviceStatus.ONLINE,
                Temperature.DEFAULT_SETPOINT);
    }
}
