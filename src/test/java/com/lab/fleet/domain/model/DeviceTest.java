package com.lab.fleet.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.fleet.domain.event.SetpointChanged;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeviceTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final InstallationId INSTALLATION_ID =
            new InstallationId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final Temperature DEFAULT = new Temperature(new BigDecimal("19.0"));
    private static final Temperature WARMER = new Temperature(new BigDecimal("21.5"));
    private static final Instant NOW = Instant.parse("2026-12-22T18:00:00Z");

    @Test
    void shouldBeOnlineWhenActivated() {
        Device device = Device.activate(ID, SERIAL_NUMBER, CUSTOMER_ID, INSTALLATION_ID);

        assertThat(device.status()).isEqualTo(DeviceStatus.ONLINE);
    }

    @Test
    void shouldStartWithASetpointOf19DegreesWhenActivated() {
        Device device = Device.activate(ID, SERIAL_NUMBER, CUSTOMER_ID, INSTALLATION_ID);

        assertThat(device.setpoint()).isEqualTo(new Temperature(new BigDecimal("19.0")));
    }

    @Test
    void shouldRememberWhichInstallationAndCustomerItComesFrom() {
        Device device = Device.activate(ID, SERIAL_NUMBER, CUSTOMER_ID, INSTALLATION_ID);

        assertThat(device.serialNumber()).isEqualTo(SERIAL_NUMBER);
        assertThat(device.customerId()).isEqualTo(CUSTOMER_ID);
        assertThat(device.installationId()).isEqualTo(INSTALLATION_ID);
    }

    @Test
    void shouldStartWithoutAnyCommand() {
        assertThat(activated().lastCommandAt()).isEmpty();
    }

    @Test
    void shouldReturnSetpointChangedWithThePreviousAndTheNewSetpoint() {
        SetpointChanged event = activated().changeSetpoint(WARMER, NOW);

        assertThat(event).isEqualTo(new SetpointChanged(ID, DEFAULT, WARMER, NOW));
    }

    @Test
    void shouldHoldTheNewSetpointAndTheTimeOfTheCommand() {
        Device device = activated();

        device.changeSetpoint(WARMER, NOW);

        assertThat(device.setpoint()).isEqualTo(WARMER);
        assertThat(device.lastCommandAt()).contains(NOW);
    }

    @Test
    void shouldAcceptTheSameSetpointAsANewCommand() {
        SetpointChanged event = activated().changeSetpoint(DEFAULT, NOW);

        assertThat(event).isEqualTo(new SetpointChanged(ID, DEFAULT, DEFAULT, NOW));
    }

    @Test
    void shouldRefuseACommandWhileOfflineAndKeepItsSetpoint() {
        Device device =
                Device.restore(ID, SERIAL_NUMBER, CUSTOMER_ID, INSTALLATION_ID, DeviceStatus.OFFLINE, DEFAULT, null);

        assertThatThrownBy(() -> device.changeSetpoint(WARMER, NOW)).isInstanceOf(DeviceOffline.class);
        assertThat(device.setpoint()).isEqualTo(DEFAULT);
        assertThat(device.lastCommandAt()).isEmpty();
    }

    @Test
    void shouldRefuseASecondCommandWithin30SecondsAndSayWhenTheNextOneIsAllowed() {
        Device device = activated();
        device.changeSetpoint(WARMER, NOW);

        assertThatThrownBy(() -> device.changeSetpoint(DEFAULT, NOW.plusSeconds(29)))
                .isInstanceOfSatisfying(
                        CommandTooSoon.class,
                        tooSoon -> assertThat(tooSoon.nextCommandAllowedAt()).isEqualTo(NOW.plusSeconds(30)));
        assertThat(device.setpoint()).isEqualTo(WARMER);
    }

    @Test
    void shouldAcceptACommand30SecondsAfterThePreviousOne() {
        Device device = activated();
        device.changeSetpoint(WARMER, NOW);

        device.changeSetpoint(DEFAULT, NOW.plusSeconds(30));

        assertThat(device.setpoint()).isEqualTo(DEFAULT);
    }

    @Test
    void shouldNotExtendTheWaitWhenACommandIsRefused() {
        Device device = activated();
        device.changeSetpoint(WARMER, NOW);
        assertThatThrownBy(() -> device.changeSetpoint(DEFAULT, NOW.plusSeconds(20)))
                .isInstanceOf(CommandTooSoon.class);

        device.changeSetpoint(DEFAULT, NOW.plusSeconds(30));

        assertThat(device.lastCommandAt()).contains(NOW.plusSeconds(30));
    }

    private static Device activated() {
        return Device.activate(ID, SERIAL_NUMBER, CUSTOMER_ID, INSTALLATION_ID);
    }
}
