package com.lab.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class FindDeviceBySerialNumberUseCaseTest {

    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final FindDeviceBySerialNumberUseCase useCase = new FindDeviceBySerialNumberUseCase(repository);

    @Test
    void shouldFindADeviceByItsSerialNumber() {
        repository.save(Device.activate(
                DeviceId.generate(),
                SERIAL_NUMBER,
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID())));

        assertThat(useCase.handle(SERIAL_NUMBER).serialNumber()).isEqualTo(SERIAL_NUMBER);
    }

    @Test
    void shouldReportAnUnknownSerialNumber() {
        assertThatThrownBy(() -> useCase.handle(SERIAL_NUMBER)).isInstanceOf(DeviceNotFound.class);
    }
}
