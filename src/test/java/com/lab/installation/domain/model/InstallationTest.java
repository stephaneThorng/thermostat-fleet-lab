package com.lab.installation.domain.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.installation.domain.event.InstallationCancelled;
import com.lab.installation.domain.event.InstallationCompleted;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InstallationTest {

    private static final InstallationId ID =
            new InstallationId(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final CustomerId CUSTOMER_ID =
            new CustomerId(UUID.fromString("22222222-2222-2222-2222-222222222222"));
    private static final Address ADDRESS = new Address("12 street des Lilas", "75011", "Paris");
    private static final SerialNumber SERIAL_NUMBER = new SerialNumber("VT-00001234");
    private static final Instant SCHEDULED_AT = Instant.parse("2026-12-22T09:00:00Z");
    private static final Instant COMPLETED_AT = Instant.parse("2026-12-22T11:30:00Z");
    private static final Instant CANCELLED_AT = Instant.parse("2026-12-21T16:00:00Z");

    @Test
    void shouldBeScheduledWhenCreated() {
        Installation installation = scheduled();

        assertThat(installation.status()).isEqualTo(InstallationStatus.SCHEDULED);
    }

    @Test
    void shouldReturnInstallationCompletedWhenCompletingScheduledInstallation() {
        InstallationCompleted event = scheduled().complete(COMPLETED_AT);

        assertThat(event).isEqualTo(new InstallationCompleted(ID, CUSTOMER_ID, SERIAL_NUMBER, COMPLETED_AT));
    }

    @Test
    void shouldBeCompletedAfterCompleting() {
        Installation installation = scheduled();

        installation.complete(COMPLETED_AT);

        assertThat(installation.status()).isEqualTo(InstallationStatus.COMPLETED);
    }

    @Test
    void shouldReturnInstallationCancelledWhenCancellingScheduledInstallation() {
        InstallationCancelled event = scheduled().cancel(CANCELLED_AT);

        assertThat(event).isEqualTo(new InstallationCancelled(ID, CUSTOMER_ID, SERIAL_NUMBER, CANCELLED_AT));
    }

    @Test
    void shouldBeCancelledAfterCancelling() {
        Installation installation = scheduled();

        installation.cancel(CANCELLED_AT);

        assertThat(installation.status()).isEqualTo(InstallationStatus.CANCELLED);
    }

    @Test
    void shouldRefuseToCompleteCancelledInstallation() {
        Installation installation = cancelled();

        assertThatThrownBy(() -> installation.complete(COMPLETED_AT)).isInstanceOf(InvalidStatusTransition.class);
        assertThat(installation.status()).isEqualTo(InstallationStatus.CANCELLED);
    }

    @Test
    void shouldRefuseToCancelCompletedInstallation() {
        Installation installation = completed();

        assertThatThrownBy(() -> installation.cancel(CANCELLED_AT)).isInstanceOf(InvalidStatusTransition.class);
        assertThat(installation.status()).isEqualTo(InstallationStatus.COMPLETED);
    }

    @Test
    void shouldRefuseToCompleteTwice() {
        Installation installation = completed();

        assertThatThrownBy(() -> installation.complete(COMPLETED_AT)).isInstanceOf(InvalidStatusTransition.class);
        assertThat(installation.status()).isEqualTo(InstallationStatus.COMPLETED);
    }

    @Test
    void shouldRefuseToCancelTwice() {
        Installation installation = cancelled();

        assertThatThrownBy(() -> installation.cancel(CANCELLED_AT)).isInstanceOf(InvalidStatusTransition.class);
        assertThat(installation.status()).isEqualTo(InstallationStatus.CANCELLED);
    }

    private static Installation scheduled() {
        return Installation.schedule(ID, CUSTOMER_ID, ADDRESS, SERIAL_NUMBER, SCHEDULED_AT);
    }

    private static Installation cancelled() {
        Installation installation = scheduled();
        installation.cancel(CANCELLED_AT);
        return installation;
    }

    private static Installation completed() {
        Installation installation = scheduled();
        installation.complete(COMPLETED_AT);
        return installation;
    }
}
