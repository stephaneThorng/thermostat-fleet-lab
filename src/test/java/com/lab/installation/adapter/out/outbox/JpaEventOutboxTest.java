package com.lab.installation.adapter.out.outbox;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.TestcontainersConfiguration;
import com.lab.installation.domain.event.InstallationCompleted;
import com.lab.installation.domain.model.CustomerId;
import com.lab.installation.domain.model.InstallationId;
import com.lab.installation.domain.model.SerialNumber;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;

/** Le contenu des messages est vérifié par InstallationControllerTest ; ici, la garantie de transaction. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class JpaEventOutboxTest {

    @Autowired
    private JpaEventOutbox outbox;

    @Test
    void shouldRefuseToAppendOutsideTheUseCaseTransaction() {
        InstallationCompleted event = new InstallationCompleted(
                InstallationId.generate(),
                new CustomerId(UUID.randomUUID()),
                new SerialNumber("VT-00001234"),
                Instant.parse("2026-12-22T11:30:00Z"));

        assertThatThrownBy(() -> outbox.append(event)).isInstanceOf(IllegalTransactionStateException.class);
    }
}
