package com.lab.fleet.adapter.in.scheduler;

import com.lab.fleet.application.SynchronizeDeviceStatusesUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Starts the status synchronization every minute (US5). Every instance's scheduler fires, but ShedLock lets only the
 * one that takes the lock in the database run it. Off in integration tests ({@code cron: "-"}), which call it.
 */
@Component
@EnableConfigurationProperties(DeviceStatusSyncProperties.class)
class DeviceStatusSyncScheduler {

    private final SynchronizeDeviceStatusesUseCase synchronizeDeviceStatuses;
    private final DeviceStatusSyncProperties properties;

    DeviceStatusSyncScheduler(
            SynchronizeDeviceStatusesUseCase synchronizeDeviceStatuses, DeviceStatusSyncProperties properties) {
        this.synchronizeDeviceStatuses = synchronizeDeviceStatuses;
        this.properties = properties;
    }

    /**
     * lockAtLeastFor keeps the lock after a quick run, so that an instance whose clock is a few seconds late does not
     * run it a second time in the same minute. lockAtMostFor frees it if the instance holding it dies.
     */
    @Scheduled(cron = "${lab.fleet.status-sync.cron}")
    @SchedulerLock(
            name = "device-status-sync",
            lockAtLeastFor = "${lab.fleet.status-sync.lock-at-least-for}",
            lockAtMostFor = "${lab.fleet.status-sync.lock-at-most-for}")
    public void synchronizeStatuses() {
        synchronizeDeviceStatuses.handle(properties.batchSize());
    }
}
