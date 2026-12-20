package com.lab.fleet.adapter.in.scheduler;

import static org.assertj.core.api.Assertions.assertThat;

import com.lab.IntegrationTest;
import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.InstallationId;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * The synchronization from the scheduler down to the database, through the real gateway simulator and ShedLock. The
 * simulator answers by the last digit of the serial number: 0 is offline, 9 an error, any other online.
 */
@IntegrationTest
@ExtendWith(OutputCaptureExtension.class)
class DeviceStatusSyncSchedulerTest {

    @Autowired
    private DeviceStatusSyncScheduler scheduler;

    @Autowired
    private DeviceRepositoryPort devices;

    @Autowired
    private JdbcTemplate jdbc;

    @BeforeEach
    void emptyTheFleetAndReleaseTheLock() {
        jdbc.update("DELETE FROM device");
        // Released, not deleted: ShedLock remembers that the row exists and only updates it afterwards.
        jdbc.update("UPDATE shedlock SET lock_until = CURRENT_TIMESTAMP(3)");
    }

    @Test
    void shouldSaveTheStatusReportedByTheGatewayAndPublishTheChange() {
        Device device = activated("VT-00004320");

        scheduler.synchronizeStatuses();

        assertThat(statusOf(device)).isEqualTo(DeviceStatus.OFFLINE);
        assertThat(jdbc.queryForObject(
                        "SELECT COUNT(*) FROM outbox_message WHERE event_type = 'DeviceStatusChanged'"
                                + " AND aggregate_id = ?",
                        Integer.class,
                        device.id().value().toString()))
                .isEqualTo(1);
    }

    /** Both instances' schedulers fire at second 0: the second one finds the lock taken and does nothing. */
    @Test
    void shouldRunOnlyOnceWhenTwoInstancesFireInTheSameMinute() {
        Device device = activated("VT-00004320");
        scheduler.synchronizeStatuses();
        assertThat(statusOf(device)).isEqualTo(DeviceStatus.OFFLINE);
        jdbc.update(
                "UPDATE device SET status = 'ONLINE' WHERE id = ?",
                device.id().value().toString());

        scheduler.synchronizeStatuses();

        assertThat(statusOf(device)).isEqualTo(DeviceStatus.ONLINE);
    }

    @Test
    void shouldLogTheSerialNumberOfADeviceTheGatewayCannotAnswerFor(CapturedOutput output) {
        Device device = activated("VT-00004329");

        scheduler.synchronizeStatuses();

        assertThat(statusOf(device)).isEqualTo(DeviceStatus.ONLINE);
        assertThat(output.getOut().lines().filter(line -> line.contains("no answer from the gateway")))
                .singleElement()
                .asString()
                .contains("\"serialNumber\":\"VT-00004329\"", "\"level\":\"WARN\"", "503");
    }

    private Device activated(String serialNumber) {
        Device device = Device.activate(
                DeviceId.generate(),
                new SerialNumber(serialNumber),
                new CustomerId(UUID.randomUUID()),
                new InstallationId(UUID.randomUUID()));
        devices.save(device);
        return device;
    }

    private DeviceStatus statusOf(Device device) {
        return devices.findById(device.id()).orElseThrow().status();
    }
}
