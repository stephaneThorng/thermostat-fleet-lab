package com.lab.fleet.domain.model;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DeviceTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final InstallationId INSTALLATION_ID =
            new InstallationId(UUID.fromString("11111111-1111-1111-1111-111111111111"));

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
}
