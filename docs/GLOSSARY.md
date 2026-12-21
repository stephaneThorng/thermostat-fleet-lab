# Glossary

The domain vocabulary of this repository (CONS-013). The brief is in French; the code, and everything else, is in
English. Code uses the names below and no synonym. Add a term in the same change that introduces the concept.

| Brief term (French) | Meaning | In the code |
|---|---|---|
| Installation | Fitting of a thermostat at a customer's by a technician, scheduled then completed or cancelled | `Installation`, `InstallationId` |
| Planifiée, terminée, annulée | Statuses of an installation; only a scheduled installation can be completed or cancelled | `InstallationStatus.SCHEDULED`, `COMPLETED`, `CANCELLED`; `Installation.schedule()`, `complete()`, `cancel()`; `POST /installations`, `/{id}/complete`, `/{id}/cancel` |
| InstallationTerminée | Event published when an installation is completed; creates the device in the Fleet context | `InstallationCompleted` |
| InstallationAnnulée | Event published when a scheduled installation is cancelled; no consumer yet | `InstallationCancelled` |
| Transition interdite | Refusal to complete or cancel an installation that is no longer scheduled (409) | `InvalidStatusTransition` |
| Client | Person at whose home the thermostat is fitted; Fleet only knows their identifier | `CustomerId` |
| Numéro de série | Identifier of a thermostat: `VT-` followed by 8 digits | `SerialNumber` |
| Parc | Bounded context controlling the thermostats in service | `com.lab.fleet` |
| Appareil | Thermostat in service, controlled by the Fleet context; created on receipt of `InstallationCompleted`, found by its serial number | `Device`, `DeviceId`, `DeviceStatus`; `Device.activate()`; `GET /devices/{id}`, `GET /devices/by-serial-number/{serialNumber}` |
| Numéro de série déjà dans le parc | Refusal to activate a second device with the same serial number: the message goes to the dead letter queue | `SerialNumberAlreadyInUse` |
| Consigne | Temperature requested from a device, 7 to 28 °C in 0.5 °C steps | `Temperature` (setpoint) |
| ConsigneModifiée | Event published when a device setpoint changes, with the previous and the new setpoint | `SetpointChanged` |
| Commande | Setpoint change request sent to a device; a command with the current setpoint is still a command | `Device.changeSetpoint()`, `ChangeDeviceSetpointUseCase`, `PUT /devices/{id}/setpoint` |
| Anti-rebond | Refusal of a command arriving less than 30 s after the previous one on the same device, across all instances (429) | `CommandTooSoon`; `Device.lastCommandAt()`, column `last_command_at` |
| Actif, hors ligne | Statuses of a device: whether the gateway can reach it; an offline device refuses commands (409) | `DeviceStatus.ONLINE`, `OFFLINE`; `DeviceOffline`; `Device.updateStatus()` |
| Passerelle | System talking to the thermostats; simulated in the lab by WireMock | `DeviceGatewayPort`, `HttpDeviceGateway`, `gateway-simulator/`; `FakeDeviceGateway` in tests |
| Synchroniser les statuts | Asking the gateway, every minute and on one instance, for the status of every device | `SynchronizeDeviceStatusesUseCase`, `UpdateDeviceStatusUseCase`, `DeviceStatusSyncScheduler` |
| Changement de statut | Event published when the gateway reports a device in another status | `DeviceStatusChanged` |
| Activation (événement) | Event published when a device enters the fleet, with its initial state | `DeviceActivated` |
| Vue de lecture | Read model of a customer's devices by status, fed by the Fleet events (CQRS) | `device_summary`, `DeviceSummary`, `DeviceSummaryPort`, `UpdateDeviceSummaryUseCase`, `GetCustomerDevicesUseCase`, `GET /customers/{id}/devices` |
| Outbox | Table where an event is written in the same transaction as the aggregate, before being published | `Outbox`, `OutboxMessage`, `OutboxRelay`, `EventOutboxPort` |
| Message déjà traité | Message whose `messageId` the consumer has already applied: ignored if delivered again | `Inbox` (shared), table `inbox_message`, keyed by consumer and `messageId` |
