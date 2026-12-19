# Projet lab Voltalis – consignes

19 déc. 2026 · @Stéphane

Un petit service « parc de thermostats » en Java 25 / Spring Boot 4, construit en DDD x hexagonal et exploité comme chez Voltalis, prêt avant l’entretien du 23 déc. 2026.

## Domaine

Le projet couvre deux bounded contexts, Installation et Parc, reliés par un seul événement : InstallationTerminée. C’est assez petit pour tenir en quatre jours et assez riche pour pratiquer agrégats, événements, outbox et état partagé entre instances.

### Contexte Installation

Un technicien planifie puis termine la pose d’un thermostat chez un client.

- **Agrégat `Installation`** (racine) : identifiant, client, adresse, numéro de série du thermostat, date prévue, statut.
- **Cycle de vie** : PLANIFIÉE → TERMINÉE, ou PLANIFIÉE → ANNULÉE. On ne termine pas une installation annulée, on n’annule pas une installation terminée.
- **Value objects** : `InstallationId`, `CustomerId`, `SerialNumber` (format imposé, par exemple `VT-` suivi de 8 chiffres), `Address`.
- **Événement publié** : `InstallationTerminée` (installationId, customerId, serialNumber, date de fin).

### Contexte Parc

Le parc pilote les thermostats en service.

- **Agrégat `Device`** (racine) : identifiant, numéro de série, client, statut (ACTIF, HORS\_LIGNE), consigne de température, date de la dernière commande.
- **Création** : un `Device` naît uniquement à la réception d’`InstallationTerminée`. Le Parc a son propre modèle et ne réutilise aucune classe du contexte Installation.
- **Règles** :
  - la consigne est comprise entre 7 °C et 28 °C, par pas de 0,5 °C (value object `Temperature` en `BigDecimal`) ;
  - pas plus d’une commande toutes les 30 secondes par appareil (anti-rebond), **valable sur toutes les instances** ;
  - un appareil HORS\_LIGNE refuse les commandes.
- **Événement publié** : `ConsigneModifiée` (deviceId, ancienne et nouvelle consigne).

### Ce que le projet fait volontairement travailler

| Notion | Où elle apparaît |
| --- | --- |
| Agrégat et invariants | Transitions de statut d’`Installation`, plage de consigne de `Device` |
| Value objects | `SerialNumber`, `Temperature`, identifiants |
| Communication entre contextes | `InstallationTerminée` via outbox et RabbitMQ |
| Référence par identifiant | Le Parc ne connaît que le `customerId` et le numéro de série |
| État partagé entre instances | Anti-rebond en base, tâche planifiée avec ShedLock |
| Idempotence | Recevoir deux fois `InstallationTerminée` ne crée pas deux appareils |

## Architecture

Une seule application Spring Boot (monolithe modulaire, comme Voltalis), avec un hexagone par bounded context. Les deux contextes communiquent uniquement par événements, pour qu’on puisse en sortir un en service plus tard sans réécrire le domaine.

### Structure des packages

```
com.lab
├── installation                      <- bounded context Installation
│   ├── domain                        <- aucun import Spring, JPA, RabbitMQ
│   │   ├── model                     Installation, InstallationId, SerialNumber, Address, InstallationStatus
│   │   ├── event                     InstallationTerminee
│   │   └── port                      InstallationRepository, EventOutbox
│   ├── application                   PlanifierInstallation, TerminerInstallation (cas d'usage)
│   └── adapter
│       ├── in/rest                   InstallationController
│       └── out
│           ├── persistence           entités JPA + JpaInstallationRepository
│           └── outbox                JpaEventOutbox
├── parc                              <- bounded context Parc
│   ├── domain
│   │   ├── model                     Device, DeviceId, Temperature, DeviceStatus
│   │   ├── event                     ConsigneModifiee
│   │   └── port                      DeviceRepository, DeviceGateway
│   ├── application                   ActiverDevice, ChangerConsigne, SynchroniserStatuts
│   └── adapter
│       ├── in/rest                   DeviceController
│       ├── in/messaging              InstallationTermineeListener (@RabbitListener)
│       ├── in/scheduler              SynchroStatutsJob (@Scheduled + ShedLock)
│       └── out
│           ├── persistence           entités JPA + JpaDeviceRepository
│           └── gateway               FakeDeviceGateway (simule la passerelle des thermostats)
└── shared
    └── outbox                        OutboxMessage, OutboxRelay (publie vers RabbitMQ)
```

### Règles à respecter

1. **Sens des dépendances** : `adapter` → `application` → `domain`, jamais l’inverse.
2. **Domaine pur** : aucune annotation Spring, JPA ou Jackson dans `domain`. Les entités JPA vivent dans `adapter/out/persistence` et l’adaptateur traduit.
3. **Contextes étanches** : aucun import de `com.lab.installation` depuis `com.lab.parc`, et inversement. Seul `shared` est commun, et il ne contient que de la technique (l’outbox), pas de métier.
4. **Agrégats riches** : la racine porte les règles (`terminer()`, `annuler()`, `changerConsigne()`), les cas d’usage orchestrent seulement.
5. **Records** pour tous les value objects et les événements ; classe classique pour les racines d’agrégat.
6. **Transaction** autour du cas d’usage, pour écrire l’agrégat et l’outbox ensemble. Choisis entre l’annotation sur le cas d’usage ou un décorateur d’infrastructure, et note pourquoi dans l’ARCHITECTURE.md.
7. **Ces règles sont vérifiées par des tests ArchUnit** : le build casse si l’une d’elles est enfreinte.

### Fichiers de départ

- `ARCHITECTURE.md` : contextes, context map, événements échangés, choix faits. C’est ton support d’entretien.
- Les normes de sth-stack pour le reste (style, tests).

## Fonctionnalités

Six user stories, à faire dans l’ordre. Les trois premières suffisent pour parler du DDD ; les suivantes servent à travailler l’exploitation.

### US1 – Planifier et terminer une installation

`POST /installations`, `POST /installations/{id}/terminer`, `POST /installations/{id}/annuler`

- [ ] Une installation est créée au statut PLANIFIÉE, avec un numéro de série valide (sinon 400).
- [ ] Terminer une installation annulée, ou annuler une installation terminée, est refusé (409) : la règle est dans l’agrégat, pas dans le contrôleur.
- [ ] Terminer une installation enregistre `InstallationTerminee` dans la table outbox, dans la même transaction.
- [ ] Tests unitaires du domaine sans Spring.

### US2 – Publier les événements (outbox)

- [ ] Un relais publie les messages en attente de l’outbox vers RabbitMQ, puis les marque comme publiés.
- [ ] Avec 2 instances, un message n’est pas traité par les deux relais (`FOR UPDATE SKIP LOCKED`).
- [ ] Si RabbitMQ est arrêté, les messages restent en attente et partent à son redémarrage.
- [ ] Le message porte l’identifiant de l’événement (`messageId`).

### US3 – Activer l’appareil dans le Parc

- [ ] À la réception d’`InstallationTerminee`, un `Device` ACTIF est créé avec une consigne par défaut de 19 °C.
- [ ] Recevoir deux fois le même événement ne crée pas deux appareils (table des messages déjà traités).
- [ ] Un message invalide part en dead letter queue après 3 tentatives, au lieu de boucler.
- [ ] `GET /devices/{serial}` renvoie l’appareil.

### US4 – Changer la consigne

`PUT /devices/{id}/consigne`

- [ ] La consigne hors plage (7 à 28 °C, pas de 0,5) est refusée par le value object `Temperature`.
- [ ] Un appareil HORS\_LIGNE refuse la commande (409).
- [ ] Une 2e commande en moins de 30 s est refusée (429), **même si elle arrive sur l’autre instance** : la date de dernière commande est en base, pas en mémoire.
- [ ] Deux commandes simultanées sur le même appareil ne se perdent pas : verrouillage optimiste avec `@Version`.
- [ ] `ConsigneModifiee` est publié via l’outbox.

### US5 – Synchroniser les statuts

- [ ] Une tâche `@Scheduled` interroge toutes les minutes la fausse passerelle et met à jour les appareils ACTIF / HORS\_LIGNE.
- [ ] Avec 2 instances, la tâche ne tourne qu’une fois par minute (ShedLock).
- [ ] La passerelle simulée répond parfois lentement ou en erreur : appels avec timeout, erreurs loguées avec le numéro de série, pas d’exception avalée.
- [ ] Les appareils sont traités par lots (pagination), pas avec un `findAll()`.

### US6 (bonus) – Vue de lecture CQRS

- [ ] Une table `device_summary` (appareils par client et par statut) est alimentée par les événements.
- [ ] `GET /customers/{id}/devices` lit uniquement cette vue.

### Contraintes Java 25 et Spring Boot 4

- Records, sealed interfaces pour les événements, pattern matching dans les `switch`.
- Virtual threads activés (`spring.threads.virtual.enabled=true`).
- `Clock` injecté partout où on lit l’heure.
- Tests d’intégration avec Testcontainers (MariaDB et RabbitMQ) ; `@MockitoBean` à la place de `@MockBean`, retiré dans Spring Boot 4.

## Infrastructure du lab

Tout tourne en local avec un seul `docker compose up`, en reproduisant l’environnement de Voltalis : plusieurs instances derrière HAProxy, MariaDB, RabbitMQ. Il n’y a pas de Kubernetes, comme chez eux. Prévois environ 6 Go de RAM libres avec ELK.

| Service | Rôle | Ce qu’il faut configurer |
| --- | --- | --- |
| `app-1`, `app-2` | Deux instances de la même image | Même image, variables d’environnement pour la base et RabbitMQ, `server.shutdown=graceful` |
| `haproxy` | Répartition de charge | `roundrobin`, health check sur `/actuator/health`, page de stats |
| `mariadb` | Base de données | Volume persistant, schéma géré par Flyway, slow query log activé |
| `rabbitmq` | Messagerie | Image avec console d’administration, exchange `lab.events`, queues et DLQ déclarées par l’application |
| `elasticsearch`, `kibana`, `filebeat` | Logs | Voir la section Observabilité |
| `prometheus`, `grafana` | Métriques | Voir la section Observabilité |

### Exercices d’exploitation à faire une fois le lab lancé

- [ ] Arrêter `app-1` : HAProxy le retire, les requêtes continuent sur `app-2`.
- [ ] Envoyer deux changements de consigne rapprochés, un sur chaque instance : le second est bien refusé.
- [ ] Arrêter RabbitMQ, terminer une installation, le relancer : l’appareil finit par être créé.
- [ ] Redéployer une instance pendant qu’on envoie des requêtes : aucune erreur grâce à l’arrêt propre.
- [ ] Provoquer une requête lente (table d’appareils remplie par un script), la retrouver dans le slow query log, l’analyser avec `EXPLAIN` et ajouter l’index.

### Bonus

- MariaDB primaire et réplica avec ProxySQL devant, pour voir la séparation lecture / écriture et le lag de réplication.
- Un playbook Ansible qui déploie l’image sur une VM locale (Vagrant ou Multipass), une instance après l’autre.

## Observabilité

C’est la partie la plus importante pour l’entretien, puisque c’est la douleur principale de Voltalis. Le but : qu’un support puisse partir d’un numéro de série et retrouver tout ce qui est arrivé à cet appareil.

### Logs (ELK)

- [ ] Logs JSON au format ECS, nativement : `logging.structured.format.console=ecs`.
- [ ] Un `traceId` dans chaque log via Micrometer Tracing, **propagé dans les messages RabbitMQ** : le log du listener du Parc porte le même `traceId` que la requête qui a terminé l’installation.
- [ ] Le contexte métier dans le MDC : `installationId`, `customerId`, `serialNumber`.
- [ ] Filebeat lit les logs des conteneurs Docker (autodiscover) et les envoie à Elasticsearch. Il tourne dans son propre conteneur, pas dans l’image de l’application.
- [ ] Une politique ILM : suppression des logs après 7 jours.
- [ ] Dans Kibana : une recherche sauvegardée « historique d’un appareil » (par `serialNumber`), un tableau de bord des erreurs par contexte, une règle d’alerte si plus de 10 erreurs en 5 minutes.
- [ ] Niveaux de log cohérents : ERROR = action requise, WARN = anomalie gérée, INFO = étape métier. Aucun secret ni donnée personnelle superflue.

### Métriques (Prometheus + Grafana)

- [ ] Actuator et Micrometer exposent `/actuator/prometheus` ; Prometheus scrape les deux instances.
- [ ] Un tableau de bord Grafana : débit, taux d’erreur et latence HTTP par endpoint, JVM (mémoire, threads), pool HikariCP, file RabbitMQ et DLQ.
- [ ] Des métriques métier : installations terminées, consignes modifiées, commandes refusées par l’anti-rebond, messages en attente dans l’outbox.
- [ ] Aucun identifiant d’appareil ou de client en tag de métrique (cardinalité) : les identifiants restent dans les logs.
- [ ] Une alerte Grafana sur un symptôme : DLQ non vide, ou outbox en attente depuis plus de 2 minutes.

### Le scénario de validation

Un client appelle : « mon thermostat VT-00001234 ne prend pas ma consigne ». Tu dois pouvoir, en moins de 2 minutes :

1. trouver dans Kibana toutes les traces de cet appareil ;
2. voir que la commande a été refusée, et pourquoi (anti-rebond, hors ligne ou hors plage) ;
3. vérifier dans Grafana si c’est un cas isolé ou général.

Si une information manque, ajoute le log ou la métrique qui l’aurait donnée. C’est exactement ce que tu raconteras en entretien.

## Build, image et sécurité

Pas de serveur CI : tout passe par un `Makefile` (ou des scripts) lancé en local, qui enchaîne les mêmes étapes qu’un vrai pipeline. L’important est la chaîne, pas l’outil.

### Le Dockerfile

- [ ] Image de base JRE 25 légère, qui reçoit uniquement le jar construit par Maven.
- [ ] Utilisateur non root, `.dockerignore`, `ENTRYPOINT` en forme JSON.
- [ ] Mémoire JVM avec `-XX:MaxRAMPercentage=75`, limite mémoire définie dans le Compose.

### Les cibles du Makefile

| Cible | Ce qu’elle fait | Échoue si… |
| --- | --- | --- |
| `make test` | `mvn verify` : tests unitaires, ArchUnit, Testcontainers | un test ou une règle d’architecture casse |
| `make scan-deps` | OWASP Dependency-Check sur les dépendances Maven | une CVE de score 7 ou plus |
| `make image` | Construit l’image taguée avec le commit Git (`lab:<sha>`), jamais `latest` seul | le build Docker échoue |
| `make scan-image` | Trivy sur l’image | une CVE critique dans l’image |
| `make up` | `docker compose up` avec la version construite | un service ne passe pas son healthcheck |
| `make ci` | Enchaîne test, scan-deps, image, scan-image | une des étapes échoue |

### Les secrets

- [ ] Aucun mot de passe dans le code, le Dockerfile ou le Compose : un fichier `.env` non commité (avec un `.env.example` versionné).
- [ ] Le `.env` est dans `.gitignore` et `.dockerignore`.

### Maintenance des dépendances

- [ ] Gestion des versions par le BOM de Spring Boot 4, aucune version en dur pour les dépendances qu’il gère.
- [ ] Bonus : Renovate sur le dépôt GitHub, pour voir les pull requests de mise à jour automatiques.
- [ ] Bonus : une recette OpenRewrite lancée sur le projet, pour comprendre comment on automatise une migration.

## Planning

Quatre jours jusqu’à mardi soir, et mercredi matin pour répéter. Si tu prends du retard, coupe les bonus et US6, jamais l’observabilité : c’est elle qui compte le plus pour ce poste.

| Jour | Objectif | Terminé quand… |
| --- | --- | --- |
| Samedi 19 (après-midi) | Squelette du projet, `ARCHITECTURE.md`, US1 | Les tests du domaine Installation passent sans Spring, ArchUnit en place |
| Dimanche 20 | US2 et US3 : outbox, RabbitMQ, contexte Parc | Terminer une installation crée l’appareil, même si RabbitMQ a été coupé entre-temps |
| Lundi 21 | US4 et US5, Dockerfile, Compose avec 2 instances et HAProxy | L’anti-rebond et la tâche planifiée se comportent bien avec 2 instances |
| Mardi 22 | Observabilité (ELK, Grafana), Makefile et scans | Le scénario de validation « VT-00001234 » se résout en moins de 2 minutes |
| Mercredi 23 (matin) | Répétition | Tu sais dérouler les explications de la section suivante à voix haute |

Utilise l’IA pour aller vite sur la configuration (Compose, Filebeat, HAProxy), mais écris toi-même le domaine et les cas d’usage : c’est ce que tu devras expliquer.

## À savoir expliquer en entretien

Le projet n’est utile que si tu sais le raconter. Avant mercredi, tu dois pouvoir répondre à voix haute à chacune de ces questions, en t’appuyant sur ton code.

**Pour l’architecte**

- [ ] Pourquoi deux contextes, et comment as-tu tracé la frontière ?
- [ ] Pourquoi un monolithe modulaire plutôt que deux microservices ?
- [ ] Comment un événement passe-t-il d’un contexte à l’autre sans être perdu ni traité deux fois ?
- [ ] Où as-tu placé la transaction, et pourquoi ?

**Pour le dev Java**

- [ ] Pourquoi `Device` est une classe et `Temperature` un record ?
- [ ] Comment gères-tu deux commandes simultanées sur le même appareil ?
- [ ] Qu’est-ce qui a changé en passant à Spring Boot 4 et Java 25 ?

**Pour l’ops**

- [ ] Qu’est-ce qui se passe quand une instance tombe ? Et pendant un redéploiement ?
- [ ] Pourquoi l’anti-rebond et la tâche planifiée ne sont-ils pas en mémoire ?
- [ ] Comment retrouves-tu le problème d’un client précis dans les logs ?
- [ ] Comment détectes-tu et traites-tu une CVE dans une dépendance ou dans l’image ?

**La phrase de conclusion**

« Pour préparer cet entretien, j’ai monté chez moi un petit environnement proche du vôtre : monolithe modulaire en DDD, deux instances derrière HAProxy, MariaDB, RabbitMQ, ELK et Grafana. Ce qui m’a le plus appris, c’est … » (à compléter avec ce qui t’a vraiment posé problème).
