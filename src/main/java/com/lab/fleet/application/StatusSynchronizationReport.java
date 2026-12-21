package com.lab.fleet.application;

/**
 * What one status synchronization did.
 *
 * @param checked devices the run went through, whatever their outcome; not the one during which the gateway went down
 * @param changed devices whose status changed
 * @param failed devices left as they were: no answer from the gateway, or changed at the same time
 * @param interrupted the run stopped early because the gateway was down
 */
public record StatusSynchronizationReport(int checked, int changed, int failed, boolean interrupted) {}
