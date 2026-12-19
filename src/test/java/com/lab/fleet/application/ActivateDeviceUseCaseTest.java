package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.SerialNumberAlreadyInUse;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ActivateDeviceUseCaseTest {

    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final ActivateDeviceUseCase useCase = new ActivateDeviceUseCase(repository);

    @Test
    void shouldSaveTheActivatedDevice() {
        useCase.handle(commandFor(SERIAL_NUMBER));

        assertThat(repository.findBySerialNumber(SERIAL_NUMBER).orElseThrow().status())
                .isEqualTo(DeviceStatus.ONLINE);
    }

    @Test
    void shouldRefuseASerialNumberAlreadyInTheFleetAndSaveNothing() {
        useCase.handle(commandFor(SERIAL_NUMBER));

        assertThatThrownBy(() -> useCase.handle(commandFor(SERIAL_NUMBER)))
                .isInstanceOf(SerialNumberAlreadyInUse.class);
        assertThat(repository.count()).isEqualTo(1);
    }

    private static ActivateDeviceCommand commandFor(SerialNumber serialNumber) {
        return new ActivateDeviceCommand(new InstallationId(UUID.randomUUID()), serialNumber, CUSTOMER_ID);
    }
}
