# Architecture — parc de thermostats

Support d'entretien : contextes, context map, événements échangés et choix faits. Les sections « Choix faits » sont à
écrire au fil du projet, avec ce qui a réellement été décidé et pourquoi.

## Vue d'ensemble

Une seule application Spring Boot 4 / Java 25 : un monolithe modulaire, avec un hexagone par bounded context. Les
deux contextes communiquent uniquement par événements (outbox, puis RabbitMQ), pour qu'on puisse sortir l'un d'eux
en service plus tard sans réécrire son domaine. Voir [ADR-0001](docs/adr/0001-monolithe-modulaire.md).

Exploitation : deux instances derrière HAProxy, MariaDB, RabbitMQ, ELK, Prometheus et Grafana.

## Bounded contexts

| | Installation | Parc |
|---|---|---|
| Rôle | Un technicien planifie puis termine la pose d'un thermostat chez un client | Piloter les thermostats en service |
| Agrégat racine | `Installation` | `Device` |
| Value objects | `InstallationId`, `CustomerId`, `SerialNumber` (`VT-` + 8 chiffres), `Address` | `DeviceId`, `Temperature` (7 à 28 °C, pas de 0,5, `BigDecimal`) |
| Cycle de vie | SCHEDULED → COMPLETED, ou SCHEDULED → CANCELLED | ACTIF ↔ HORS_LIGNE |
| Invariants | On ne termine pas une installation annulée ; on n'annule pas une installation terminée | Consigne dans la plage ; une commande au plus toutes les 30 s par appareil, sur toutes les instances ; un appareil HORS_LIGNE refuse les commandes |
| Publie | `InstallationCompleted` | `ConsigneModifiee` |
| Consomme | — | `InstallationCompleted` (crée le `Device`) |

Le Parc a son propre modèle : il ne réutilise aucune classe d'Installation et ne connaît d'elle que le `customerId`
et le numéro de série (référence par identifiant).

## Context map

```mermaid
flowchart LR
    subgraph Installation["Installation (amont)"]
        I[Installation] --> OI[(outbox)]
    end
    subgraph Parc["Parc (aval)"]
        L[InstallationCompletedListener] --> D[Device]
        D --> OP[(outbox)]
    end
    OI -- relais --> X{{"RabbitMQ<br/>exchange lab.events"}}
    X -- InstallationCompleted --> L
    OP -- relais --> X
```

- Relation : Installation est en amont et Parc en aval. Le contrat entre eux est l'événement `InstallationCompleted`,
  publié dans un format d'échange (published language) qui ne contient pas les classes du domaine.
- Le listener du Parc traduit ce message dans son propre modèle (couche anticorruption minimale).

## Événements échangés

| Événement | Émetteur | Contenu | Consommateurs |
|---|---|---|---|
| `InstallationCompleted` | Installation | `installationId`, `customerId`, `serialNumber`, `completedAt` ; le `messageId` est dans l'enveloppe, généré par l'outbox | Parc (création du `Device`) |
| `InstallationCancelled` | Installation | `installationId`, `customerId`, `serialNumber`, `cancelledAt` | Aucun pour l'instant |
| `ConsigneModifiee` | Parc | `deviceId`, ancienne et nouvelle consigne | Vue de lecture `device_summary` (US6) |

Exchange : `lab.events`. Queues, routing keys et DLQ : à compléter quand l'application les déclare (US2, US3).

### Trajet d'un événement, sans perte ni double traitement

1. Le cas d'usage écrit l'agrégat et le message outbox **dans la même transaction**.
2. Le relais lit les messages en attente (`FOR UPDATE SKIP LOCKED`, pour que deux instances ne prennent pas le même),
   les publie vers RabbitMQ avec `messageId` = identifiant de l'événement, puis les marque publiés. Si RabbitMQ est
   arrêté, ils restent en attente.
3. Le listener vérifie dans la table des messages déjà traités qu'il ne connaît pas ce `messageId` (idempotence),
   applique le cas d'usage et enregistre le `messageId` dans la même transaction.
4. Un message invalide part en dead letter queue après 3 tentatives.

Livraison « au moins une fois » côté publication, rendue « une seule fois » en effet par l'idempotence du consommateur.

## Structure des packages

```
com.lab
├── installation | parc        un bounded context = un hexagone
│   ├── domain                 model, event, port : aucun import Spring, JPA, Jackson, RabbitMQ
│   ├── application            cas d'usage : orchestrent, ne décident rien
│   └── adapter
│       ├── in                 rest, messaging, scheduler
│       └── out                persistence, outbox, gateway
└── shared
    └── outbox                 technique uniquement : OutboxMessage, OutboxRelay
```

## Règles et leur vérification

| Règle | Vérifiée par |
|---|---|
| Dépendances `adapter` → `application` → `domain` | `ArchitectureTest.dependenciesShouldPointTowardsTheDomain` |
| Domaine pur | `ArchitectureTest.domainShouldDependOnNoFramework` |
| Contextes étanches, `shared` sans métier | `installationShouldNotKnowParc`, `parcShouldNotKnowInstallation`, `sharedShouldNotKnowAnyContext` |
| Adaptateurs entrants via les cas d'usage | `inboundAdaptersShouldNotReachPortsOrOutboundAdapters` |
| Événements en records / sealed interface | `eventsShouldBeRecordsOrSealedInterfaces` |
| `Clock` injecté | `timeShouldComeFromAnInjectedClock` |
| Frontières des modules (`installation`, `parc` → `shared :: outbox` seulement) | `ModularityTest` (Spring Modulith) |
| Agrégats riches, records pour les value objects | Revue |

Diagrammes des modules (C4, PlantUML) : générés par `ModularityTest` dans `target/spring-modulith-docs`.

## Choix faits

À écrire au fil du projet : la décision, les options écartées, la raison en une phrase.

### Agrégat : comment il refuse et comment il publie
L'agrégat porte la règle, change son état et **rend l'événement** qu'il produit ; une règle violée lève une exception
métier d'une hiérarchie `sealed`, traduite en HTTP par un `switch` exhaustif (409, 429). Écartés : le résultat typé
(un type par méthode) et la collecte interne des événements (état caché, inutile pour un événement par commande).
Voir [ADR-0002](docs/adr/0002-ddd-dans-l-hexagone.md).

### Spring Modulith : vérifier les modules, pas publier les événements
Spring Modulith vérifie les frontières des modules et génère leurs diagrammes. Son registre d'événements (une outbox
clé en main) est volontairement écarté : l'outbox est écrite à la main pour en maîtriser chaque garantie. À évaluer
en dernière étape. Voir [ADR-0003](docs/adr/0003-spring-modulith-verification.md).

### Transaction : annotation sur le cas d'usage ou décorateur d'infrastructure ?
`@Transactional` sur la méthode `handle` du cas d'usage. La transaction se lit là où l'orchestration a lieu (charger,
appeler l'agrégat, enregistrer, écrire l'outbox), et la couche application dépend déjà de Spring (`@Service`). Le
décorateur d'infrastructure garderait l'application sans Spring, mais au prix d'une classe de plus par cas d'usage ou
d'un port de transaction, sans gain pour un monolithe qui ne changera pas de framework ; le domaine, lui, reste pur.
Ce qui protège ce choix :
- `ArchitectureTest.useCasesShouldOpenTheTransaction` : une méthode publique de cas d'usage sans `@Transactional`
  casse le build ;
- `JpaEventOutbox.append` est en `Propagation.MANDATORY` : écrire un événement hors de la transaction de l'agrégat
  lève une exception au lieu de l'écrire seul ;
- verrouillage optimiste (`@Version`) en READ COMMITTED : une modification concurrente de la même installation est
  refusée (409) au lieu d'être écrasée. En REPEATABLE READ, MariaDB 11.8 détecte le conflit lui-même (erreur 1020)
  et Spring le traduit en erreur technique (500).

### Anti-rebond partagé entre instances
*À trancher (US4) : où est stockée la date de dernière commande, et comment la vérification résiste à deux instances.*

### Concurrence sur un même appareil
*À trancher (US4) : verrouillage optimiste `@Version`, et ce que reçoit le client perdant.*

### Tâche planifiée sur deux instances
*À trancher (US5) : ShedLock, durée du verrou.*
