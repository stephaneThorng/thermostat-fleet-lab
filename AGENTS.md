# AGENTS.md

## What this repo is
Lab de préparation d'entretien : un service « parc de thermostats » en deux bounded contexts, Installation (un
technicien planifie puis termine la pose d'un thermostat) et Parc (pilotage des thermostats en service), reliés par
l'événement `InstallationCompleted` (« InstallationTerminée » dans les consignes). Entrées : API REST, consommateur RabbitMQ, tâche planifiée. Le cahier des charges
est `Projet lab Voltalis – consignes.md` ; l'architecture et les choix sont dans `ARCHITECTURE.md`.

## Mandatory reading
A trivial change (text, comment, configuration value, a rename inside one file) needs only this file. Before
creating a building block or changing a behavior, read:
1. `docs/conventions/architecture.md`, `docs/conventions/consistency.md`, `docs/conventions/code-design.md`, the
   architecture below and `docs/GLOSSARY.md`.
2. `docs/conventions/languages/java.md`, and `docs/conventions/languages/java-examples.md` when writing a new building
   block.
3. `docs/conventions/testing.md` before writing a test; `docs/conventions/good-practices.md` before touching external
   input, identity, time, errors, logs or configuration; `docs/conventions/operations.md` before adding an outbound
   call, a cache, an in-memory store or a log; `docs/adr/` before a structural change.
4. `docs/DEVIATIONS.md` before imitating existing code: imitate the examples and the conventions, not a listed gap.

**Le domaine et les cas d'usage sont écrits par l'utilisateur** (ce qu'il devra expliquer en entretien) : un agent
n'écrit pas de code dans `domain` ni `application` sans qu'on le lui demande explicitement. La configuration
(Compose, Filebeat, HAProxy, Grafana…) et les adaptateurs peuvent être générés.

## Definition of done
- Every behavior change comes with its tests, written first (TEST-005).
- The diff contains only what the task requires (CONS-008). A gap you notice outside the task (rule identifier,
  file) is reported in your final answer, not fixed: the user decides whether to fix it or list it in
  `docs/DEVIATIONS.md`.
- The full build command below is green (TEST-007); a change visible from outside was exercised for real (TEST-009).

## Stack
- Java 25 (records, sealed interfaces, pattern matching dans les `switch`, virtual threads activés).
- Spring Boot 4.2 (starters modulaires : `spring-boot-starter-webmvc`, `-data-jpa`, `-flyway`, `-rabbitmq`,
  `-actuator`) ; versions gérées par le BOM de Spring Boot, aucune version en dur pour ce qu'il gère.
- MariaDB 11.8, schéma géré par Flyway (`src/main/resources/db/migration`).
- RabbitMQ 4, exchange `lab.events`, queues et DLQ déclarées par l'application.
- Observabilité : logs JSON ECS natifs, Micrometer Tracing (Brave), Actuator + Prometheus.
- Tests : JUnit 5, ArchUnit, Testcontainers 2 (MariaDB, RabbitMQ), `@MockitoBean` (plus de `@MockBean` en Boot 4).
- Outillage : Maven Wrapper, Spotless (palantir-java-format), JaCoCo, JSpecify.
- Spring Modulith 2.2 : vérification et documentation des modules uniquement ; **ne pas** ajouter
  `spring-modulith-starter-core` ni `spring-modulith-events-*` : l'outbox est écrite à la main (ADR-0003).

## Commands
Pas de CI : tout tourne en local (plus tard via le `Makefile`). Docker doit tourner pour les tests d'intégration.
1. Un test pendant qu'on itère : `./mvnw test -Dtest=ArchitectureTest`
2. Formater : `./mvnw spotless:apply` (le build échoue sur du code non formaté)
3. Build complet, pour déclarer terminé : `./mvnw verify` (compilation, formatage, tests unitaires, ArchUnit,
   Testcontainers, rapport JaCoCo dans `target/site/jacoco`)
4. Lancer l'application en local, MariaDB et RabbitMQ en conteneurs : `./mvnw spring-boot:test-run`

Variables d'environnement (base, RabbitMQ) : `.env.example`, à copier en `.env` (jamais commité).

## Architecture
Architecture propre au dépôt, imposée par les consignes (ARCH-010) : un monolithe modulaire, un hexagone par bounded
context ([ADR-0001](docs/adr/0001-monolithe-modulaire.md)). Elle s'inspire de
`docs/conventions/architectures/hexagonal.md` mais suit le nommage des consignes, pas celui de HEXA-004 / HEXA-005.
- `domain` (`model`, `event`, `port`) : agrégats, value objects, événements et ports sortants. Bibliothèque standard
  uniquement (ARCH-001). Les agrégats sont riches ([ADR-0002](docs/adr/0002-ddd-dans-l-hexagone.md)) : la racine
  porte les règles (`complete()`, `cancel()`, et côté Parc le changement de consigne), change son état et **rend l'événement** produit ;
  une règle violée lève une exception métier d'une hiérarchie `sealed` du contexte. Ne pas les réécrire en fonctions
  pures ni en résultats typés malgré PRAC-013 et CONS-005 (voir `docs/DEVIATIONS.md`).
- `application` : un cas d'usage par classe, nommée `<Action>UseCase` et sans interface (`ScheduleInstallationUseCase`,
  `CompleteInstallationUseCase`…), avec une méthode publique `handle(<Action>Command)` ; elle orchestre l'agrégat et
  les ports et ouvre la transaction (ARCH-003). Il ne décide rien.
- `adapter/in` (`rest`, `messaging`, `scheduler`) appelle les cas d'usage ; `adapter/out` (`persistence`, `outbox`,
  `gateway`) implémente les ports du domaine et traduit (entités JPA, DTO) : un objet du domaine ne sort jamais tel
  quel (ARCH-004).
- Code en anglais ; les termes français des consignes correspondent aux noms du code dans `docs/GLOSSARY.md`.
- Dépendances : `adapter` → `application` → `domain`. `installation` et `parc` ne s'importent jamais ;
  `shared` ne contient que de la technique (outbox).
- Composition : Spring (scan des composants, constructeurs) ; `Clock` fourni par `com.lab.ClockConfiguration`.

## Layout
`$M` = `src/main/java/com/lab`, `$T` = `src/test/java/com/lab`.
- `$M/installation`, `$M/parc` : les deux bounded contexts, même structure (voir Architecture).
- `$M/shared/outbox` : `OutboxMessage`, `OutboxRelay`.
- `$T/architecture/ArchitectureTest.java` : les règles d'architecture.
- `$T/TestcontainersConfiguration.java` : MariaDB et RabbitMQ pour les tests d'intégration et `spring-boot:test-run`.
- `src/main/resources/db/migration` : migrations Flyway (`V<n>__<description>.sql`).

## How the conventions are enforced here
| Rule | Mechanism |
|---|---|
| ARCH-001, ARCH-006, TEST-003, règles 1, 2, 3 et 5 des consignes | `ArchitectureTest` (ArchUnit), dans `./mvnw verify` |
| Frontières des modules ([ADR-0003](docs/adr/0003-spring-modulith-verification.md)) | `ModularityTest` (Spring Modulith `verify()`), dans `./mvnw verify` |
| JAVA-009 (pas de `now()` sans `Clock`) | `ArchitectureTest.timeShouldComeFromAnInjectedClock` |
| JAVA-008 (injection par constructeur) | `ArchitectureTest.noFieldInjection` |
| JAVA-010 | Spotless (`spotless:check` dans `verify`) |
| JAVA-015, TEST-010 | JaCoCo (`target/site/jacoco`) ; pas de serveur Sonar |
| JAVA-001 | `@NullMarked` dans chaque `package-info.java` ; pas de vérificateur de nullité, contrôle en revue |
| Tout le reste | Revue |

## Recipes
**Ajouter un cas d'usage** : écrire d'abord le test du comportement dans l'agrégat (`$T/<contexte>/domain/model`, sans
Spring ni double), puis le cas d'usage dans `$M/<contexte>/application`, testé avec des fakes écrits à la main des
ports (TEST-001). Exemples : EX-01 à EX-04 de `java-examples.md`.

**Ajouter une route REST** : contrôleur et DTO dans `$M/<contexte>/adapter/in/rest`, erreurs en Problem Details
(400 validation, 409 règle métier, 429 anti-rebond), test par un vrai appel HTTP.

**Ajouter une table** : nouvelle migration `V<n>__<description>.sql`, jamais modifier une migration appliquée
(ARCH-009) ; entité JPA et adaptateur dans `adapter/out/persistence`, test contre MariaDB (Testcontainers).

## Pitfalls
- `JAVA_HOME` doit pointer vers un JDK 25 : avec un JDK 21, Maven échoue sur `release version 25 not supported`.
- `src/test/resources/archunit.properties` met `archRule.failOnEmptyShould=false` tant que les contextes sont vides ;
  à repasser à `true` dès que les deux contextes ont du code.
- Spring Boot 4 : `@MockBean` n'existe plus (utiliser `@MockitoBean`) ; Jackson 3 (`tools.jackson`) ; les starters
  de test sont par module (`spring-boot-starter-webmvc-test`…).
- Testcontainers 2 : artefacts renommés (`testcontainers-mariadb`, `org.testcontainers.mariadb.MariaDBContainer`).

## Conventions version
0.5.1
