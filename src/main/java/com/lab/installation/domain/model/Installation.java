package com.lab.installation.domain.model;

import com.lab.installation.domain.event.InstallationCancelled;
import com.lab.installation.domain.event.InstallationCompleted;
import java.time.Instant;

/** Racine d'agrégat : porte les règles de transition de statut (ADR-0002). */
public final class Installation {

    private final InstallationId id;
    private final CustomerId customerId;
    private final Address address;
    private final SerialNumber serialNumber;
    private final Instant scheduledAt;
    private InstallationStatus status;

    private Installation(
            InstallationId id,
            CustomerId customerId,
            Address address,
            SerialNumber serialNumber,
            Instant scheduledAt,
            InstallationStatus status) {
        this.id = id;
        this.customerId = customerId;
        this.address = address;
        this.serialNumber = serialNumber;
        this.scheduledAt = scheduledAt;
        this.status = status;
    }

    public static Installation schedule(
            InstallationId id, CustomerId customerId, Address address, SerialNumber serialNumber, Instant scheduledAt) {
        return new Installation(id, customerId, address, serialNumber, scheduledAt, InstallationStatus.SCHEDULED);
    }

    /** Recharge une installation existante, dans le statut où elle a été enregistrée (adaptateur de persistance). */
    public static Installation restore(
            InstallationId id,
            CustomerId customerId,
            Address address,
            SerialNumber serialNumber,
            Instant scheduledAt,
            InstallationStatus status) {
        return new Installation(id, customerId, address, serialNumber, scheduledAt, status);
    }

    public InstallationCompleted complete(Instant completedAt) {
        if (status != InstallationStatus.SCHEDULED) {
            throw new InvalidStatusTransition(id, status, InstallationStatus.COMPLETED);
        }
        status = InstallationStatus.COMPLETED;
        return new InstallationCompleted(id, customerId, serialNumber, completedAt);
    }

    public InstallationCancelled cancel(Instant cancelledAt) {
        if (status != InstallationStatus.SCHEDULED) {
            throw new InvalidStatusTransition(id, status, InstallationStatus.CANCELLED);
        }
        status = InstallationStatus.CANCELLED;
        return new InstallationCancelled(id, customerId, serialNumber, cancelledAt);
    }

    public InstallationId id() {
        return id;
    }

    public CustomerId customerId() {
        return customerId;
    }

    public Address address() {
        return address;
    }

    public SerialNumber serialNumber() {
        return serialNumber;
    }

    public Instant scheduledAt() {
        return scheduledAt;
    }

    public InstallationStatus status() {
        return status;
    }
}
