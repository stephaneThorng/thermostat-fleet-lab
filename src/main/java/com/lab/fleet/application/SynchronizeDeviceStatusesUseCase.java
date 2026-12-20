package com.lab.fleet.application;

import com.lab.fleet.domain.model.Device;
import com.lab.fleet.domain.model.DeviceId;
import com.lab.fleet.domain.model.DeviceStatus;
import com.lab.fleet.domain.port.DeviceGatewayPort;
import com.lab.fleet.domain.port.DeviceRepositoryPort;
import com.lab.fleet.domain.port.DeviceStatusUnavailable;
import com.lab.fleet.domain.port.GatewayUnavailable;
import java.util.List;
import org.jspecify.annotations.Nullable;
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
        int checked = 0;
        int changed = 0;
        int failed = 0;
        @Nullable DeviceId after = null;
        List<Device> batch;
        try {
            do {
                batch = deviceRepository.findBatchAfter(after, batchSize);
                for (Device device : batch) {
                    checked++;
                    switch (synchronize(device)) {
                        case CHANGED -> changed++;
                        case UNCHANGED -> {}
                        case FAILED -> failed++;
                    }
                }
                after = batch.isEmpty() ? after : batch.getLast().id();
            } while (batch.size() == batchSize);
        } catch (GatewayUnavailable gatewayDown) {
            log.atWarn()
                    .setCause(gatewayDown)
                    .addKeyValue("checked", checked)
                    .log("status synchronization interrupted: the gateway is unavailable, the next run will retry");
            return new StatusSynchronizationReport(checked, changed, failed, true);
        }
        log.atInfo()
                .addKeyValue("checked", checked)
                .addKeyValue("changed", changed)
                .addKeyValue("failed", failed)
                .log("status synchronization finished");
        return new StatusSynchronizationReport(checked, changed, failed, false);
    }

    /** Only a device reported in another status than the one read is opened again, in a transaction of its own. */
    private Outcome synchronize(Device device) {
        DeviceStatus reportedStatus;
        try {
            reportedStatus = gateway.statusOf(device.serialNumber());
        } catch (DeviceStatusUnavailable noAnswer) {
            log.atWarn()
                    .setCause(noAnswer)
                    .addKeyValue("device.id", device.id().value())
                    .addKeyValue("serialNumber", device.serialNumber().value())
                    .addKeyValue("status", device.status())
                    .log("device status not synchronized: no answer from the gateway, status kept");
            return Outcome.FAILED;
        }
        if (reportedStatus == device.status()) {
            return Outcome.UNCHANGED;
        }
        try {
            boolean statusChanged =
                    updateDeviceStatus.handle(new UpdateDeviceStatusCommand(device.id(), reportedStatus));
            return statusChanged ? Outcome.CHANGED : Outcome.UNCHANGED;
        } catch (OptimisticLockingFailureException changedMeanwhile) {
            log.atWarn()
                    .addKeyValue("device.id", device.id().value())
                    .addKeyValue("serialNumber", device.serialNumber().value())
                    .log(
                            "device status not synchronized: the device changed at the same time, the next run will retry");
            return Outcome.FAILED;
        }
    }

    private enum Outcome {
        CHANGED,
        UNCHANGED,
        FAILED
    }
}
