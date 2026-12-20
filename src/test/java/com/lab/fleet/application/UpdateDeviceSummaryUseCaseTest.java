package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.fleet.domain.event.DeviceActivated;
import com.lab.fleet.domain.event.DeviceStatusChanged;
import com.lab.fleet.domain.event.SetpointChanged;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UpdateDeviceSummaryUseCaseTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final Temperature DEFAULT = Temperature.DEFAULT_SETPOINT;
    private static final Temperature WARMER = new Temperature(new BigDecimal("21.5"));
    private static final Instant ACTIVATED_AT = Instant.parse("2026-12-22T18:00:00Z");

    private final InMemoryDeviceSummaries summaries = new InMemoryDeviceSummaries();
    private final UpdateDeviceSummaryUseCase useCase = new UpdateDeviceSummaryUseCase(summaries);

    @Test
    void shouldAddAnActivatedDeviceToItsCustomersDevices() {
        useCase.handle(activated());

        assertThat(summaries.findByCustomer(CUSTOMER_ID))
                .containsExactly(new DeviceSummary(ID, CUSTOMER_ID, SERIAL_NUMBER, DeviceStatus.ONLINE, DEFAULT));
    }

    @Test
    void shouldFollowTheSetpointAndTheStatusOfTheDevice() {
        useCase.handle(activated());

        useCase.handle(new SetpointChanged(ID, DEFAULT, WARMER, ACTIVATED_AT.plusSeconds(10)));
        useCase.handle(
                new DeviceStatusChanged(ID, DeviceStatus.ONLINE, DeviceStatus.OFFLINE, ACTIVATED_AT.plusSeconds(60)));

        assertThat(summaries.findByCustomer(CUSTOMER_ID))
                .containsExactly(new DeviceSummary(ID, CUSTOMER_ID, SERIAL_NUMBER, DeviceStatus.OFFLINE, WARMER));
    }

    /** Two instances relay the outbox: an event can arrive after a newer one, and must not undo it. */
    @Test
    void shouldIgnoreAChangeOlderThanTheOneAlreadyApplied() {
        useCase.handle(activated());
        useCase.handle(new SetpointChanged(ID, WARMER, DEFAULT, ACTIVATED_AT.plusSeconds(40)));

        useCase.handle(new SetpointChanged(ID, DEFAULT, WARMER, ACTIVATED_AT.plusSeconds(10)));

        assertThat(summaries.findByCustomer(CUSTOMER_ID).getFirst().setpoint()).isEqualTo(DEFAULT);
    }

    @Test
    void shouldApplyTheSameEventTwiceAsOnce() {
        useCase.handle(activated());
        useCase.handle(activated());

        assertThat(summaries.findByCustomer(CUSTOMER_ID)).hasSize(1);
    }

    /** The change overtook the activation: it is kept, and the device shows it once the activation arrives. */
    @Test
    void shouldKeepAChangeThatArrivesBeforeTheActivation() {
        useCase.handle(new SetpointChanged(ID, DEFAULT, WARMER, ACTIVATED_AT.plusSeconds(10)));
        assertThat(summaries.findByCustomer(CUSTOMER_ID)).isEmpty();

        useCase.handle(activated());

        assertThat(summaries.findByCustomer(CUSTOMER_ID))
                .containsExactly(new DeviceSummary(ID, CUSTOMER_ID, SERIAL_NUMBER, DeviceStatus.ONLINE, WARMER));
    }

    private static DeviceActivated activated() {
        return new DeviceActivated(ID, SERIAL_NUMBER, CUSTOMER_ID, DeviceStatus.ONLINE, DEFAULT, ACTIVATED_AT);
    }
}
