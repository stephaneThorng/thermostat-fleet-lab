package com.lab.fleet.application;

import static com.lab.fleet.application.SynchronizeDeviceStatusesUseCase.Outcome.CHANGED;
import static com.lab.fleet.application.SynchronizeDeviceStatusesUseCase.Outcome.FAILED;
import static com.lab.fleet.application.SynchronizeDeviceStatusesUseCase.Outcome.UNCHANGED;
import static java.util.Collections.frequency;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.port.DeviceGatewayPort;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import com.lab.fleet.domain.port.DeviceStatusUnavailable;
import com.lab.fleet.domain.port.GatewayUnavailable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * US5: asks the gateway for the status of every device, batch by batch, and saves the ones that changed. A device
 * without answer keeps its status and the others go on; a gateway down stops the run, retried by the next one.
 */
@Service
public class SynchronizeDeviceStatusesUseCase {

    private static final Logger log = LoggerFactory.getLogger(SynchronizeDeviceStatusesUseCase.class);

    private final DeviceRepositoryPort deviceRepository;
    private final DeviceGatewayPort gateway;
    private final UpdateDeviceStatusUseCase updateDeviceStatus;

    public SynchronizeDeviceStatusesUseCase(
            DeviceRepositoryPort deviceRepository,
            DeviceGatewayPort gateway,
            UpdateDeviceStatusUseCase updateDeviceStatus) {
        this.deviceRepository = deviceRepository;
        this.gateway = gateway;
        this.updateDeviceStatus = updateDeviceStatus;
    }

    /**
     * No transaction around the run: it would hold a database connection during every call to the gateway. Each
     * device that changed is saved in its own short transaction, by UpdateDeviceStatusUseCase.
     */
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public StatusSynchronizationReport handle(int batchSize) {
        List<Outcome> outcomes = new ArrayList<>();
        try {
            forEachDevice(batchSize, device -> outcomes.add(synchronize(device)));
        } catch (GatewayUnavailable gatewayDown) {
            StatusSynchronizationReport report = reportOf(outcomes, true);
            logInterrupted(report, gatewayDown);
            return report;
        }
        StatusSynchronizationReport report = reportOf(outcomes, false);
        logFinished(report);
        return report;
    }

    /** Reads the fleet batch by batch, each one after the last device of the previous one (keyset pagination). */
    private void forEachDevice(int batchSize, Consumer<Device> action) {
        List<Device> batch = deviceRepository.findBatchAfter(null, batchSize);
        while (!batch.isEmpty()) {
            batch.forEach(action);
            batch = deviceRepository.findBatchAfter(batch.getLast().id(), batchSize);
        }
    }

    /** Only a device reported in another status than the one read is opened again, in a transaction of its own. */
    private Outcome synchronize(Device device) {
        DeviceStatus reportedStatus;
        try {
            reportedStatus = gateway.statusOf(device.serialNumber());
        } catch (DeviceStatusUnavailable noAnswer) {
            logNoAnswer(device, noAnswer);
            return FAILED;
        }
        if (reportedStatus == device.status()) {
            return UNCHANGED;
        }
        try {
            boolean statusChanged =
                    updateDeviceStatus.handle(new UpdateDeviceStatusCommand(device.id(), reportedStatus));
            return statusChanged ? CHANGED : UNCHANGED;
        } catch (OptimisticLockingFailureException changedMeanwhile) {
            logChangedMeanwhile(device);
            return FAILED;
        }
    }

    private static StatusSynchronizationReport reportOf(List<Outcome> outcomes, boolean interrupted) {
        return new StatusSynchronizationReport(
                outcomes.size(), frequency(outcomes, CHANGED), frequency(outcomes, FAILED), interrupted);
    }

    enum Outcome {
        CHANGED,
        UNCHANGED,
        FAILED
    }

    // The logs, out of the flow above.

    private static void logNoAnswer(Device device, DeviceStatusUnavailable noAnswer) {
        log.atWarn()
                .setCause(noAnswer)
                .addKeyValue("device.id", device.id().value())
                .addKeyValue("serialNumber", device.serialNumber().value())
                .addKeyValue("status", device.status())
                .log("device status not synchronized: no answer from the gateway, status kept");
    }

    private static void logChangedMeanwhile(Device device) {
        log.atWarn()
                .addKeyValue("device.id", device.id().value())
                .addKeyValue("serialNumber", device.serialNumber().value())
                .log("device status not synchronized: the device changed at the same time, the next run will retry");
    }

    private static void logInterrupted(StatusSynchronizationReport report, GatewayUnavailable gatewayDown) {
        log.atWarn()
                .setCause(gatewayDown)
                .addKeyValue("checked", report.checked())
                .log("status synchronization interrupted: the gateway is unavailable, the next run will retry");
    }

    private static void logFinished(StatusSynchronizationReport report) {
        log.atInfo()
                .addKeyValue("checked", report.checked())
                .addKeyValue("changed", report.changed())
                .addKeyValue("failed", report.failed())
                .log("status synchronization finished");
    }
}
