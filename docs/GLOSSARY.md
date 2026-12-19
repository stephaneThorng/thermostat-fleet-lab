# Glossary

The domain vocabulary of this repository (CONS-013). Code uses these terms and no synonym. Add a term in the same
change that introduces the concept.

| Term | Meaning | In the code |
|---|---|---|
| Installation | Pose d'un thermostat chez un client par un technicien, planifiée puis terminée ou annulée | `Installation`, `InstallationId` |
| Planifiée, terminée, annulée | Statuts d'une installation ; seule une installation planifiée peut être terminée ou annulée | `InstallationStatus.SCHEDULED`, `COMPLETED`, `CANCELLED` ; `Installation.schedule()`, `complete()`, `cancel()` |
| InstallationTerminée | Événement publié quand une installation est terminée ; crée l'appareil dans le Parc | `InstallationCompleted` |
| InstallationAnnulée | Événement publié quand une installation planifiée est annulée ; aucun consommateur pour l'instant | `InstallationCancelled` |
| Transition interdite | Refus de terminer ou d'annuler une installation qui n'est plus planifiée (409) | `InvalidStatusTransition` |
| Client | Personne chez qui le thermostat est posé ; le Parc ne le connaît que par son identifiant | `CustomerId` |
| Numéro de série | Identifiant d'un thermostat : `VT-` suivi de 8 chiffres | `SerialNumber` |
| Appareil | Thermostat en service, piloté par le Parc ; naît à la réception d'`InstallationCompleted` | `Device`, `DeviceId`, `DeviceStatus` |
| Consigne | Température demandée à un appareil, de 7 à 28 °C par pas de 0,5 °C | `Temperature` |
| Commande | Demande de changement de consigne envoyée à un appareil | changement de consigne du `Device` (nom à fixer avec le Parc) |
| Anti-rebond | Refus d'une commande arrivée moins de 30 s après la précédente sur le même appareil, toutes instances confondues | date de dernière commande de `Device` |
| Hors ligne | Statut d'un appareil injoignable ; il refuse les commandes | `DeviceStatus.HORS_LIGNE` |
| Passerelle | Système qui parle aux thermostats ; simulée dans le lab | `DeviceGatewayPort`, `FakeDeviceGateway` |
| Outbox | Table où un événement est écrit dans la même transaction que l'agrégat, avant d'être publié | `OutboxMessage`, `OutboxRelay`, `EventOutboxPort` |
