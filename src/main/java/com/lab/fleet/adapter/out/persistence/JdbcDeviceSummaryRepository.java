package com.lab.fleet.adapter.out.persistence;

import com.lab.fleet.domain.model.CustomerId;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.model.DeviceSummary;
import com.lab.fleet.domain.model.SerialNumber;
import com.lab.fleet.domain.model.Temperature;
import com.lab.fleet.domain.port.DeviceSummaryPort;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * The device_summary read model in plain SQL: no entity and no version, since nobody edits a line of the view, the
 * events overwrite it. Every write is an upsert where, field by field, the most recent change wins: the result is the
 * same whatever the order the events arrive in, and whether one arrives twice.
 */
@Component
class JdbcDeviceSummaryRepository implements DeviceSummaryPort {

    private static final String ADD = """
            INSERT INTO device_summary
                (device_id, customer_id, serial_number, status, status_changed_at, setpoint, setpoint_changed_at)
            VALUES (?, ?, ?, ?, ?, ?, ?)
            ON DUPLICATE KEY UPDATE
                customer_id = VALUES(customer_id),
                serial_number = VALUES(serial_number),
            """ + mostRecentWins("status") + ", " + mostRecentWins("setpoint");

    private static final String UPDATE_STATUS = """
            INSERT INTO device_summary (device_id, status, status_changed_at) VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE
            """ + mostRecentWins("status");

    private static final String UPDATE_SETPOINT = """
            INSERT INTO device_summary (device_id, setpoint, setpoint_changed_at) VALUES (?, ?, ?)
            ON DUPLICATE KEY UPDATE
            """ + mostRecentWins("setpoint");

    private final JdbcTemplate jdbc;

    JdbcDeviceSummaryRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void add(DeviceSummary summary, Instant activatedAt) {
        jdbc.update(
                ADD,
                summary.deviceId().value().toString(),
                summary.customerId().value().toString(),
                summary.serialNumber().value(),
                summary.status().name(),
                utc(activatedAt),
                summary.setpoint().value(),
                utc(activatedAt));
    }

    @Override
    public void updateStatus(DeviceId deviceId, DeviceStatus status, Instant changedAt) {
        jdbc.update(UPDATE_STATUS, deviceId.value().toString(), status.name(), utc(changedAt));
    }

    @Override
    public void updateSetpoint(DeviceId deviceId, Temperature setpoint, Instant changedAt) {
        jdbc.update(UPDATE_SETPOINT, deviceId.value().toString(), setpoint.value(), utc(changedAt));
    }

    @Override
    public List<DeviceSummary> findByCustomer(CustomerId customerId) {
        return jdbc.query(
                """
                SELECT device_id, customer_id, serial_number, status, setpoint
                FROM device_summary WHERE customer_id = ? ORDER BY serial_number""", JdbcDeviceSummaryRepository::toSummary, customerId.value().toString());
    }

    /**
     * The field and its time take the incoming values only when the line has none yet, or an older one. MariaDB
     * applies the assignments left to right: the field is decided before its time changes.
     */
    private static String mostRecentWins(String field) {
        String isMoreRecent = "(%1$s_changed_at IS NULL OR %1$s_changed_at < VALUES(%1$s_changed_at))".formatted(field);
        return """
                %1$s = IF(%2$s, VALUES(%1$s), %1$s), \
                %1$s_changed_at = IF(%2$s, VALUES(%1$s_changed_at), %1$s_changed_at)""".formatted(field, isMoreRecent);
    }

    private static DeviceSummary toSummary(ResultSet row, int rowNumber) throws SQLException {
        return new DeviceSummary(
                new DeviceId(UUID.fromString(row.getString("device_id"))),
                new CustomerId(UUID.fromString(row.getString("customer_id"))),
                new SerialNumber(row.getString("serial_number")),
                DeviceStatus.valueOf(row.getString("status")),
                new Temperature(row.getBigDecimal("setpoint")));
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
