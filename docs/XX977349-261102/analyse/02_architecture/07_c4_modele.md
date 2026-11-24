# 7. Modèle C4 — du contexte au code

> Quatre niveaux de zoom : **C1** système dans son environnement, **C2** conteneurs déployables,
> **C3** composants d'un conteneur, **C4** code d'un composant. Notation Mermaid C4 (rendue par
> GitHub et la plupart des éditeurs Markdown). Les systèmes externes marqués « à confirmer »
> dépendent du Devis.

## C1 — Contexte du système

```mermaid
C4Context
  title C1 — VINA SAD dans son environnement
  Person(sa, "Super-administrateur", "Exploitant de la plateforme : tenants, modules, modèles")
  Person(ta, "Administrateur du tenant", "Établissement : comptes, rôles, listes, formulaires")
  Person(int, "Intervenant SAD", "Infirmière, TS, ergothérapeute, auxiliaire — web et mobile")
  Person(ges, "Gestionnaire", "Listes d'attente, charge, indicateurs")
  Person(usg, "Usager et proche aidant", "Espace usager, mesures, messages")
  Person(aud, "Auditeur de l'organisme", "Journaux, incidents, exports")
  System(vina, "VINA SAD", "Plateforme multi-établissement d'informatisation des soins à domicile, hébergée au Canada")
  System_Ext(iclsc, "I-CLSC", "Statistiques d'intervention (à confirmer)")
  System_Ext(idx, "Index patient / DSQ", "Identité et résumé de santé (à confirmer)")
  System_Ext(rh, "Système RH / horaires", "Disponibilités (à confirmer)")
  System_Ext(idp, "Fournisseur d'identité du réseau", "Fédération OIDC/SAML (option par tenant)")
  System_Ext(cour, "Relais de courriel institutionnel", "Notifications neutres")
  System_Ext(sup, "Billetterie de soutien", "Hébergée au Canada")
  System_Ext(ia, "Fournisseur d'IA autorisé", "Seulement si module IA activé et autorisé (10.26)")
  Rel(sa, vina, "Administre la plateforme")
  Rel(ta, vina, "Paramètre son établissement")
  Rel(int, vina, "Documente et planifie")
  Rel(ges, vina, "Pilote")
  Rel(usg, vina, "Consulte et transmet")
  Rel(aud, vina, "Vérifie")
  Rel(vina, iclsc, "Transmet les statistiques")
  Rel(vina, idx, "Identifie l'usager")
  Rel(vina, rh, "Lit les horaires")
  Rel(vina, idp, "Fédère l'authentification")
  Rel(vina, cour, "Envoie des notifications")
  Rel(vina, sup, "Ouvre et suit les demandes")
  Rel(vina, ia, "Demande une synthèse (autorisée)")
```

## C2 — Conteneurs

```mermaid
C4Container
  title C2 — Conteneurs de VINA SAD
  Person(int, "Intervenant SAD")
  Person(usg, "Usager")
  Person(adm, "Administrateurs et gestionnaires")
  System_Boundary(vina, "VINA SAD (Canada)") {
    Container(web, "Application web", "Angular 21, nginx non privilégié", "Interfaces pilotées par la navigation serveur et les référentiels")
    Container(mobi, "Application intervenant", "Expo / React Native", "Tournée et documentation hors ligne, stockage chiffré")
    Container(mobu, "Application usager", "Expo / React Native", "Mesures, questionnaires, messages (existante)")
    Container(api, "API applicative", "Java 21, Spring Boot 3.5, hexagonal", "Modules activables, garde module + permission + portée")
    Container(ordo, "Ordonnanceur", "Spring Scheduling (même image)", "Échéances, rappels, minuteries de workflow, purge")
    Container(rt, "Temps réel", "STOMP sur WebSocket, LiveKit", "Notifications et appels vidéo")
    ContainerDb(db, "Base transactionnelle", "PostgreSQL 16, RLS, réplication", "Données des tenants, paramétrage, journal chaîné")
    ContainerDb(obj, "Stockage objet", "Compatible S3, chiffré par tenant", "Documents, paquets de réversibilité")
    Container(kms, "Gestion des clés", "KMS canadien", "Une clé de chiffrement par tenant")
    Container(obs, "Observabilité", "Métriques, traces, journaux techniques", "SLI, alertes, sans donnée de santé")
  }
  Rel(int, web, "HTTPS")
  Rel(int, mobi, "Utilise")
  Rel(usg, mobu, "Utilise")
  Rel(adm, web, "HTTPS")
  Rel(web, api, "JSON/HTTPS, témoin de session HttpOnly")
  Rel(mobi, api, "JSON/HTTPS, synchronisation idempotente")
  Rel(mobu, api, "JSON/HTTPS")
  Rel(web, rt, "WebSocket")
  Rel(api, db, "JDBC, rôle applicatif et établissement posés à chaque emprunt (RLS, ADR-0090)")
  Rel(api, obj, "S3")
  Rel(api, kms, "Chiffre / déchiffre")
  Rel(ordo, db, "JDBC")
  Rel(api, obs, "Métriques et traces")
```

| Conteneur | Mise à l'échelle | État | Données de santé |
|---|---|---|---|
| Application web | Horizontale (statique) | Aucun | Affichées, jamais stockées |
| API applicative | Horizontale, sans état (session en base) | Aucun en mémoire | Traitées |
| Ordonnanceur | Une instance active (verrou distribué en base) | Aucun | Traitées |
| Temps réel | Horizontale avec courtier | Sessions | Notifications neutres seulement |
| Base | Primaire + réplique synchrone + réplique de relève | Oui | Oui (RLS, chiffrement) |
| Stockage objet | Géré | Oui | Oui (clé par tenant) |
| Application intervenant | Appareils | File chiffrée, bornée | Oui, durée paramétrable |

## C3 — Composants de l'API applicative

```mermaid
C4Component
  title C3 — Composants de l'API (hexagonale, par contexte métier)
  Container_Boundary(api, "API applicative") {
    Component(web, "Adaptateurs web", "Contrôleurs REST", "Validation aux frontières, erreurs typées → ProblemDetail")
    Component(garde, "Garde d'autorisation", "Application", "Session → tenant actif → module actif → permission → portée")
    Component(nav, "Navigation", "Application", "Menu calculé : modules actifs ∩ permissions")
    Component(plat, "Plateforme", "Domaine + application", "Tenants, contrats, modules, modèles, licences")
    Component(ref, "Référentiels", "Domaine + application", "Types, valeurs, attributs sémantiques, libellés")
    Component(idn, "Identité et rôles", "Domaine + application", "Comptes, MFA, rôles dynamiques, attributions")
    Component(form, "Moteur de formulaires", "Domaine", "Définitions versionnées, instances, signatures")
    Component(wf, "Moteur de cycles de vie", "Domaine", "États = valeurs de référentiel, transitions, minuteries")
    Component(sad, "Modules SAD", "Domaine + application", "Demande, évaluation, plan, planification, terrain, notes, statistiques")
    Component(conf, "Conformité", "Domaine + application", "Audit chaîné, incidents, réversibilité, soutien, IA")
    Component(reg, "Registre de modules", "Infrastructure", "Découvre les descripteurs au démarrage")
    Component(jpa, "Adaptateurs de persistance", "JPA", "Mappage, requêtes, RLS")
    Component(ext, "Adaptateurs externes", "HTTP", "I-CLSC, index patient, courriel, IA autorisée")
  }
  ContainerDb(db, "PostgreSQL")
  Rel(web, garde, "Chaque cas d'utilisation déclare son exigence")
  Rel(web, nav, "GET /api/moi/navigation")
  Rel(garde, plat, "Module actif?")
  Rel(garde, idn, "Permission et portée?")
  Rel(sad, ref, "Lit les attributs sémantiques")
  Rel(sad, form, "Saisit dans un formulaire publié")
  Rel(sad, wf, "Fait transiter")
  Rel(conf, jpa, "Écrit le journal")
  Rel(reg, plat, "Alimente le catalogue")
  Rel(jpa, db, "SQL")
  Rel(sad, ext, "Statistiques, identité")
```

Règles de dépendance (vérifiées par ArchUnit) : adaptateurs → application → domaine; le domaine
n'importe ni Spring, ni JPA, ni HTTP; un module métier ne lit pas les tables d'un autre module
(port de lecture ou événement); toute énumération du domaine figure sur la liste blanche technique.

## C4 — Code : la garde d'autorisation et un référentiel

```mermaid
classDiagram
  direction LR
  class CasDUtilisation {
    <<application>>
    +executer(ContexteAutorisation, Commande)
  }
  class ContexteAutorisation {
    <<domaine>>
    +exiger(Exigence)
    +tenant() IdentifiantEtablissement
  }
  class Exigence {
    <<valeur>>
    CleDeModule module
    CleDePermission permission
    Portee portee
  }
  class RegistreDActivation {
    <<port>>
    +estActif(tenant, CleDeModule, LocalDate) boolean
  }
  class DepotRoles {
    <<port>>
    +permissionsDe(compte, tenant, date) Set~CleDePermission~
  }
  class ModuleInactif {
    <<exception typée>>
  }
  class PermissionRefusee {
    <<exception typée>>
  }
  class ValeurReferentiel {
    <<entité de domaine>>
    UUID id
    CleDeType type
    CodeDeValeur code
    AttributsSemantiques attributs
    boolean actif
    +desactiver(Instant)
    +estUtilisableLe(LocalDate) boolean
  }
  class AttributsSemantiques {
    <<valeur>>
    +booleen(nom) boolean
    +entier(nom) int
  }
  CasDUtilisation --> ContexteAutorisation : exiger()
  ContexteAutorisation --> Exigence
  ContexteAutorisation ..> RegistreDActivation
  ContexteAutorisation ..> DepotRoles
  ContexteAutorisation ..> ModuleInactif : lève
  ContexteAutorisation ..> PermissionRefusee : lève
  ValeurReferentiel *-- AttributsSemantiques
```

Lecture : un cas d'utilisation ne décide jamais sur un code de valeur (`if (etat == "TERMINE")`);
il interroge un attribut sémantique déclaré (`etat.attributs().booleen("est_terminal")`). Le code
reste stable quand un établissement renomme, ajoute ou désactive une valeur.

## Correspondance avec le dépôt

| Niveau | Où dans `telesoin/` |
|---|---|
| C2 Application web | `telesoin-ui/` |
| C2 Applications mobiles | `telesoin-mobile/` (usager); application intervenant à créer (US-406) |
| C2 API, ordonnanceur | `telesoin-api/telesoin-bootstrap` (assemblage), `OrdonnanceurEcheances` |
| C3 Domaine | `telesoin-api/telesoin-domain/src/main/java/ca/vinaitsolution/telesoin/domain/<contexte>` |
| C3 Application | `telesoin-api/telesoin-application/…/application/<contexte>` |
| C3 Adaptateurs | `telesoin-api/telesoin-infrastructure/…/infrastructure/{web,persistance,securite,…}` |
| C4 Garde actuelle | `domain/partage/ContexteAutorisation.java` (à étendre par US-105, US-204) |
