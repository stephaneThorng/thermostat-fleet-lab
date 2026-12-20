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

class GetDeviceUseCaseTest {

    private static final DeviceId ID = new DeviceId(UUID.fromString("33333333-3333-3333-3333-333333333333"));

    private final InMemoryDeviceRepository repository = new InMemoryDeviceRepository();
    private final GetDeviceUseCase useCase = new GetDeviceUseCase(repository);

    @Test
    void shouldFindADeviceByItsId() {
        repository.save(Device.activate(
                ID,
                new SerialNumber("VT-00001234"),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID())));

        assertThat(useCase.handle(ID).id()).isEqualTo(ID);
    }

    @Test
    void shouldReportAnUnknownId() {
        assertThatThrownBy(() -> useCase.handle(ID)).isInstanceOf(DeviceNotFound.class);
    }
}
