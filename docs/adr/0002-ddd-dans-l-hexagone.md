# ADR-0002 — DDD dans l'hexagone : l'agrégat rend son événement, une règle violée lève une exception métier

Status: proposed · Date: 2026-12-19

## Context
Les consignes demandent du DDD (agrégats riches, value objects, événements) placé dans une architecture hexagonale
(ADR-0001). Les conventions de `docs/conventions/` décrivent l'hexagone mais penchent vers un « functional core » :
objets immuables (PRAC-002), règles en fonctions pures qui rendent leur décision comme une valeur (PRAC-013), issues
métier attendues dans le type de retour plutôt qu'en exception (CONS-005). Un agrégat DDD est au contraire une classe
à identité, qui change d'état et refuse une transition interdite. Il faut aussi décider comment les événements
sortent de l'agrégat pour rejoindre l'outbox. Sans décision écrite, un agent qui lit les conventions transformerait
les agrégats en fonctions pures.

## Options considered
**Comment l'agrégat signale un refus**
- **Exception métier** : le DDD le plus répandu ; le code nominal reste linéaire. Risque : oublier de traiter un cas.
- **Résultat typé** (`sealed` : accepté | refusé) : conforme à CONS-005, mais un type de résultat par méthode métier
  et un `switch` à chaque appel.

**Comment l'événement sort de l'agrégat**
- **La méthode rend l'événement** (`InstallationCompleted complete(...)`) : explicite, rien à oublier.
- **L'agrégat collecte ses événements** dans une liste interne, vidée par le cas d'usage (`pullEvents()`) : utile
  quand une méthode émet plusieurs événements, mais un état caché qu'on peut oublier de vider. La variante Spring
  (`AbstractAggregateRoot`, `@DomainEvents`) est exclue : pas de Spring dans le domaine.

## Decision
L'agrégat rend son événement ; une règle violée lève une exception métier d'une hiérarchie `sealed`.
- **Racine d'agrégat** (`Installation`, `Device`) : classe classique, avec identité et cycle de vie, sans setter.
  Chaque méthode métier vérifie sa règle, change l'état et **rend l'événement** qu'elle produit. L'heure arrive en
  paramètre (`Instant`, lu depuis le `Clock` par le cas d'usage).

  ```java
  public InstallationCompleted complete(Instant completedAt) {
      if (status != InstallationStatus.SCHEDULED) {
          throw new InvalidStatusTransition(id, status, InstallationStatus.COMPLETED);
      }
      status = InstallationStatus.COMPLETED;
      return new InstallationCompleted(id, customerId, serialNumber, completedAt);
  }
  ```
- **Exceptions métier** : une hiérarchie `sealed` par contexte, sans dépendance technique, qui porte l'identifiant
  concerné et la raison. Installation : `InstallationRuleViolation permits InvalidStatusTransition`. Parc : anti-rebond et appareil hors
  ligne (noms à fixer avec le Parc).
- **Value objects et événements** : records, validés dans le constructeur compact. Une valeur invalide reçue de
  l'extérieur (numéro de série, consigne hors plage) est rejetée à la frontière lors du parsing (PRAC-015) : donnée mal
  formée, 400.
- **Cas d'usage** : chargent l'agrégat par son port, appellent la méthode métier, enregistrent l'agrégat et écrivent
  l'événement rendu dans l'outbox, dans la même transaction. Ils ne décident rien.
- **Adaptateurs entrants** : un seul `@RestControllerAdvice` par contexte traduit les exceptions métier avec un
  `switch` exhaustif sur la hiérarchie `sealed`, sans `default` : `InvalidStatusTransition` et appareil hors ligne → 409,
  anti-rebond → 429, conflit `@Version` → 409. Il logue chaque refus en WARN avec sa raison et l'identifiant de
  l'appareil, et incrémente un compteur par raison.

Raison : la règle reste dans l'agrégat, comme le veut le DDD, et le chemin nominal reste linéaire. La hiérarchie
`sealed` garde la garantie que donnerait un résultat typé : le compilateur refuse un `switch` qui oublie une raison.

## Consequences
- Les tests du domaine vérifient l'événement rendu, l'état de l'agrégat et l'exception levée, sans Spring ni double.
- La raison d'un refus de consigne (anti-rebond, hors ligne, hors plage) est loguée et comptée au même endroit : c'est
  ce que le scénario « VT-00001234 » demande.
- Si une méthode doit un jour émettre plusieurs événements, elle rend une liste ; passer à la collecte interne serait
  un nouvel ADR.
- Écarts acceptés aux conventions, listés dans `docs/DEVIATIONS.md` : PRAC-002 (racines d'agrégat mutables),
  PRAC-013 et CONS-005 (règle violée = exception métier). CODE-003 reste respectée : une commande rend son propre
  résultat, l'événement.
