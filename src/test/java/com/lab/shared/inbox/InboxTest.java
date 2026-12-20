package com.lab.shared.inbox;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.lab.IntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** The inbox against a real MariaDB: one record per consumer and message, only inside the consumer's transaction. */
@IntegrationTest
class InboxTest {

    private static final String CONSUMER = "fleet.installation-completed";

    @Autowired
    private Inbox inbox;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldSayAMessageIsNewOnlyTheFirstTime() {
        UUID messageId = UUID.randomUUID();

        assertThat(recordInATransaction(CONSUMER, messageId)).isTrue();
        assertThat(recordInATransaction(CONSUMER, messageId)).isFalse();
    }

    /** Two consumers of the same event each apply it once: one must not make the other skip it. */
    @Test
    void shouldKeepTheMessagesOfEachConsumerApart() {
        UUID messageId = UUID.randomUUID();
        recordInATransaction(CONSUMER, messageId);

        assertThat(recordInATransaction("installation.something-else", messageId))
                .isTrue();
    }

    @Test
    void shouldForgetTheRecordWhenTheConsumersTransactionRollsBack() {
        UUID messageId = UUID.randomUUID();
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {
            inbox.recordIfNew(CONSUMER, messageId);
            status.setRollbackOnly();
        });

        assertThat(recordInATransaction(CONSUMER, messageId)).isTrue();
    }

    /** Outside the consumer's transaction, the record and the change it stands for could diverge. */
    @Test
    void shouldRefuseToRecordOutsideATransaction() {
        assertThatThrownBy(() -> inbox.recordIfNew(CONSUMER, UUID.randomUUID()))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    private boolean recordInATransaction(String consumer, UUID messageId) {
        return Boolean.TRUE.equals(
                new TransactionTemplate(transactionManager).execute(status -> inbox.recordIfNew(consumer, messageId)));
    }
}
