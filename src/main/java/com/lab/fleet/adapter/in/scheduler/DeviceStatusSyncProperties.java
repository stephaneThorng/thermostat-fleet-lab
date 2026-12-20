package com.lab.fleet.adapter.in.scheduler;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings of the status synchronization ({@code lab.fleet.status-sync}); {@code cron} and the lock durations are read
 * by DeviceStatusSyncScheduler's annotations.
 *
 * @param batchSize devices read from the database at a time
 */
@ConfigurationProperties("lab.fleet.status-sync")
record DeviceStatusSyncProperties(int batchSize) {

    DeviceStatusSyncProperties {
        if (batchSize < 1) {
            throw new IllegalArgumentException("lab.fleet.status-sync.batch-size must be at least 1");
        }
    }
}
