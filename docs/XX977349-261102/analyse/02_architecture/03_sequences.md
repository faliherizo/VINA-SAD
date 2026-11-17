# 3. Diagrammes de séquence

> Révision 2026-11-16. Participants nommés selon la pile réelle (Angular, Spring hexagonal,
> PostgreSQL). S1 à S6 : socle dynamique (MANDAT). S7 à S10 : conformité (SOURCE). S11 à S13 : SAD
> (PROPOSITION).

## S1 — Démarrage : auto-enregistrement du catalogue de modules (US-103)

```mermaid
sequenceDiagram
  participant BOOT as Bootstrap Spring
  participant REG as RegistreDeModules
  participant D as DescripteurDeModule (beans)
  participant DB as PostgreSQL
  BOOT->>REG: au démarrage
  REG->>D: découvrir tous les descripteurs
  D-->>REG: clé, version, dépendances, permissions, types de référentiels, paramètres, navigation
  REG->>REG: valider le graphe de dépendances (pas de cycle, clés uniques)
  alt graphe invalide
    REG-->>BOOT: échec du démarrage (ErreurDeCatalogue)
  else valide
    REG->>DB: upsert module_catalogue, permission_catalogue, type_referentiel, type_parametre
    REG->>DB: marquer retiree_a les capacités disparues (jamais supprimer)
  end
```

## S2 — Super-admin : inscrire un tenant et lui appliquer un modèle (US-101, US-102, US-106)

```mermaid
sequenceDiagram
  actor SA as Super-admin
  participant UI as Angular /plateforme/tenants
  participant API as API plateforme
  participant UC as InscrireUnTenant
  participant MOD as AppliquerUnModele
  participant DB as PostgreSQL
  participant AUD as Audit
  SA->>UI: Nouveau tenant (code, nom, région, contrat lot/dates)
  UI->>API: POST /api/plateforme/tenants
  API->>UC: exiger(plateforme.administrer)
  UC->>DB: code unique? région = valeur plateforme active?
  UC->>DB: insérer tenant (état « en préparation») + contrat_tenant
  UC->>AUD: TenantInscrit
  API-->>UI: 201 + id
  SA->>UI: Appliquer le modèle « SAD standard v3 »
  UI->>API: POST /api/plateforme/tenants/{id}/modeles {modeleId, simulation:true}
  API->>MOD: calculer le rapport (à créer / déjà présent / conflits)
  MOD-->>UI: aperçu
  SA->>UI: Confirmer
  UI->>API: POST … {simulation:false}
  MOD->>DB: créer référentiels, rôles, paramètres, formulaires, workflows (idempotent)
  MOD->>AUD: ModeleApplique
  SA->>UI: Ouvrir le premier compte administrateur
  UI->>API: POST /api/plateforme/tenants/{id}/administrateurs
  API-->>UI: invitation envoyée (le super-admin ne reçoit aucun rôle du tenant)
```

## S3 — Super-admin : activer / désactiver un module (US-104)

```mermaid
sequenceDiagram
  actor SA as Super-admin
  participant UI as Fiche tenant, onglet Modules
  participant UC as ChangerActivationModule
  participant CAT as module_catalogue
  participant TM as tenant_module
  participant BUS as Événements de domaine
  SA->>UI: Basculer « sad-terrain » sur Actif, effet 2027-03-01
  UI->>UC: PUT /api/plateforme/tenants/{id}/modules/sad-terrain
  UC->>CAT: dépendances de sad-terrain
  UC->>TM: dépendances actives pour ce tenant?
  alt dépendance manquante
    UC-->>UI: 409 DependanceDeModuleManquante [sad-planification]
    UI-->>SA: message : activer d'abord « Planification des visites »
  else configuration invalide (schéma)
    UC-->>UI: 422 ConfigurationDeModuleInvalide (champ, raison)
  else
    UC->>TM: enregistrer (actif, effectif_du, configuration, auteur)
    UC->>BUS: ModuleActive(tenant, module, date)
    BUS-->>BUS: invalider caches navigation et permissions du tenant
    UC-->>UI: 200
  end
  Note over SA,UC: Désactivation : refusée (409) si un module actif en dépend;<br/>sinon écrans masqués, API → 404 ModuleInactif, données conservées.
```

## S4 — Utilisateur : connexion et navigation calculée (US-105)

```mermaid
sequenceDiagram
  actor U as Intervenant
  participant UI as Angular
  participant API as API
  participant NAV as CalculerMaNavigation
  participant DB as PostgreSQL
  U->>UI: Se connecter (mot de passe + TOTP)
  UI->>API: POST /api/session
  API-->>UI: témoin HttpOnly (tenant issu du compte)
  UI->>API: GET /api/moi/navigation
  API->>NAV: modules actifs du tenant ∩ permissions de mes rôles actifs
  NAV->>DB: tenant_module, attribution_role, role_permission
  NAV-->>UI: groupes et entrées (clés i18n, chemins, permission)
  UI-->>U: menu construit — aucune liste locale
  U->>UI: Saisir /sad/planification à la main (module inactif)
  UI->>API: GET /api/sad/visites
  API-->>UI: 404 ModuleInactif
  UI-->>U: page « Module non disponible pour votre établissement »
```

## S5 — Admin du tenant : gérer une liste et l'utiliser dans un formulaire (US-202, US-203)

```mermaid
sequenceDiagram
  actor TA as Admin du tenant
  participant UI as /administration/referentiels
  participant API as API referentiel
  participant DB as PostgreSQL
  participant BUS as Événements
  actor I as Intervenant
  participant F as Écran de saisie
  TA->>UI: Référentiel « Motif d'annulation de visite » → Ajouter
  UI->>API: POST /api/admin/referentiels/motif-annulation-visite/valeurs {code, fr, en, ordre, attributs}
  API->>API: exiger(module sad-planification actif, referentiel.administrer)
  API->>DB: valider attributs contre schema_attributs; unicité (tenant, type, code)
  API->>DB: insérer valeur + libellés + historique
  API->>BUS: ReferentielModifie(tenant, type)
  BUS-->>API: invalider cache (tenant, type)
  API-->>UI: 201
  I->>F: Annuler une visite
  F->>API: GET /api/referentiels/motif-annulation-visite?actifs=true
  API-->>F: valeurs actives triées, libellés fr-CA
  F-->>I: ts-selection-referentiel avec la nouvelle valeur
  TA->>UI: Désactiver une valeur déjà utilisée
  UI->>API: POST …/valeurs/{id}/desactivation
  API-->>UI: 200 (DELETE refusé : ValeurReferencee)
```

## S6 — Admin du tenant : créer un rôle (US-204)

```mermaid
sequenceDiagram
  actor TA as Admin du tenant
  participant UI as /administration/roles
  participant UC as DefinirUnRole
  participant DB as PostgreSQL
  TA->>UI: Nouveau rôle « Infirmière SAD », cocher permissions
  UI->>UC: POST /api/admin/roles
  UC->>DB: permissions ∈ modules actifs du tenant? (sinon 422 PermissionHorsModuleActif)
  UC->>DB: permission plateforme demandée? (sinon refus définitif PermissionPlateformeInterdite)
  UC->>DB: insérer role, libellés, role_permission (version 1)
  TA->>UI: Attribuer à un compte, portée « équipe Rimouski-Est », du 2027-01-10
  UI->>UC: POST /api/admin/comptes/{id}/roles
  UC->>DB: plafond de licences atteint? (rôle consomme_licence) → 409 PlafondDeLicencesAtteint
  UC->>DB: insérer attribution_role
```

## S7 — Journalisation et consultation par l'organisme (US-301)

```mermaid
sequenceDiagram
  participant UC as Tout cas d'utilisation
  participant AUD as JournalDAudit
  participant DB as evenement_audit
  actor AO as Auditeur de l'organisme
  UC->>AUD: consigner(acteur, permission, action, ressource, résultat)
  AUD->>DB: lire dernière empreinte du tenant
  AUD->>DB: insérer avec empreinte = H(précédente ‖ contenu)
  AO->>DB: GET /api/admin/audit?du=&au=&acteur= (permission audit.consulter)
  DB-->>AO: événements + vérification de chaîne (intègre / rompue à l'événement n)
  Note over DB: Purge seulement au-delà de max(12 mois, paramètre de rétention)
```

## S8 — Événement de sécurité (US-306) — Contrat 10.23.05

```mermaid
sequenceDiagram
  participant DET as Détection (SIEM / supervision)
  actor RS as Responsable sécurité fournisseur
  participant REG as Registre des événements
  actor O as Organisme public
  DET->>RS: alerte
  RS->>REG: ouvrir l'événement (détecté_à, connu_à)
  REG->>REG: préserver preuves, horodater
  RS->>O: signalement IMMÉDIAT (canal sécurisé) : i) renseignements visés ii) circonstances iii) période iv) date de connaissance v) nb personnes / résidents QC vi) mesures
  loop au fil de l'enquête
    RS->>REG: compléter les rubriques
    REG->>O: mise à jour
  end
  RS->>REG: rapport post-événement (causes, actions, mesures préventives)
  REG->>O: transmission du rapport
  O-->>REG: clôture ou demande de suivi
```

## S9 — Fin de contrat : extraction puis destruction (US-304, US-305)

```mermaid
sequenceDiagram
  actor SA as Super-admin
  participant T as Tenant (état « en clôture »)
  participant EX as ProduirePaquetDeReversibilite
  participant OBJ as Stockage chiffré
  actor O as Organisme public
  participant DES as DetruireLesDonneesDuTenant
  SA->>T: Passer en clôture (date d'expiration du contrat)
  T->>EX: minuterie : échéance = expiration + 30 j
  EX->>OBJ: export complet (JSON Lines + CSV + documents + dictionnaire + manifeste SHA-256)
  EX->>O: mise à disposition sécurisée
  O-->>EX: accusé de réception et validation de complétude
  SA->>DES: lancer la destruction (après validation)
  DES->>DES: effacer base, répliques, sauvegardes, caches, préproduction, conteneurs, billetterie; détruire la clé du tenant
  DES->>DES: journal d'effacement (conservé 3 ans)
  DES->>O: attestation signée (annexe 10.23.06 C) — échéance fin + 60 j
```

## S10 — Usage de l'IA (US-310) — Contrat 10.26

```mermaid
sequenceDiagram
  actor I as Intervenant
  participant UI as Angular
  participant G as Garde
  participant REGIA as Registre d'autorisations IA
  participant IA as Module ia-assistance
  I->>UI: Demander une synthèse
  UI->>G: POST /api/ia/syntheses
  G->>G: module ia-assistance actif pour le tenant? (désactivé par défaut)
  G->>REGIA: autorisation écrite en vigueur pour cette finalité?
  alt absente ou retirée
    G-->>UI: 404 ModuleInactif / 403 UsageIANonAutorise
  else
    G->>IA: traiter (hébergement au Canada déclaré dans l'autorisation)
    IA-->>UI: proposition marquée « générée — à valider »
    I->>UI: Valider ou rejeter (validation humaine obligatoire)
  end
```

## S11 — Demande de services et triage (US-401, PROPOSITION)

```mermaid
sequenceDiagram
  actor AG as Agent d'accueil
  participant UI as /sad/demandes
  participant UC as RecevoirUneDemande
  participant WF as Moteur de workflow
  participant DB as PostgreSQL
  AG->>UI: Nouvelle demande (source, programme, priorité : référentiels)
  UI->>UC: POST /api/sad/demandes + formulaire versionné
  UC->>WF: démarrer workflow « demande-sad » version publiée du tenant
  WF->>DB: état initial (valeur avec est_initial = true), échéance = priorité.delai_cible
  AG->>UI: Compléter puis « Envoyer au triage »
  UI->>WF: transition (permission demande.trier exigée par la définition)
  WF->>DB: état suivant, trace
```

## S12 — Tournée hors ligne et synchronisation (US-406, US-407, PROPOSITION)

```mermaid
sequenceDiagram
  actor INF as Intervenante à domicile
  participant APP as App Expo intervenant
  participant Q as File locale chiffrée
  participant API as API sad-terrain
  INF->>APP: Ouvrir la tournée (réseau disponible)
  APP->>API: GET /api/sad/tournees/moi?date=
  API-->>APP: visites + dossiers minimaux + formulaires + référentiels (avec versions)
  INF->>APP: Documenter la visite (hors réseau)
  APP->>Q: enregistrer (id local, version de base, horodatage)
  Note over APP,Q: Durée de conservation locale = paramètre du tenant
  APP->>API: au retour du réseau : POST /api/sad/synchronisations (lot idempotent)
  alt conflit (version serveur plus récente)
    API-->>APP: 409 par élément, avec version serveur
    APP-->>INF: résolution guidée
  else
    API-->>APP: 200, accusés par élément
    APP->>Q: purger les éléments acquittés
  end
```

## S13 — Signature et cosignature d'une note (US-408, PROPOSITION)

```mermaid
sequenceDiagram
  actor P as Professionnel
  actor C as Cosignataire
  participant UC as SignerUneNote
  participant DB as PostgreSQL
  P->>UC: Signer la note
  UC->>DB: profession du signataire requiert_cosignature? (attribut de référentiel)
  alt cosignature requise
    UC->>DB: état « en attente de cosignature », tâche au cosignataire
    C->>UC: Cosigner
  end
  UC->>DB: signature (empreinte du contenu), verrouillage à signe_a + paramètre « note.delai-verrouillage »
  Note over UC,DB: Après verrouillage : correction = nouvelle version liée, motif obligatoire
```

## S14 — Relève régionale (exploitation, RTO 2 h / RPO 15 min)

```mermaid
sequenceDiagram
  participant SYN as Sondes synthétiques (2 régions)
  actor AST as Astreinte exploitation
  actor RES as Responsable d'exploitation
  participant R2 as Région de relève
  participant DNS as DNS / basculement
  actor ORG as Organisme public
  SYN->>AST: SLO-2 en échec 5 min (région principale)
  AST->>AST: Déclarer un incident P1, horodater
  AST->>ORG: Avis d'incident (canal convenu)
  AST->>RES: Proposer la relève régionale
  RES-->>AST: Décision (≤ 20 min)
  AST->>R2: Promouvoir la réplique, démarrer les instances (procédure scriptée)
  R2-->>AST: Base promue, perte mesurée ≤ 15 min de transactions
  AST->>DNS: Basculer vers la relève
  SYN->>R2: Sondes vertes
  AST->>ORG: Service rétabli, perte de données et suites
  Note over AST,ORG: Rapport post-incident; retour vers la région principale en fenêtre planifiée
```

## S15 — Mise en production progressive

```mermaid
sequenceDiagram
  actor DEV as Équipe produit
  participant CI as Chaîne d'intégration
  participant PREP as Préproduction
  participant PROD as Production
  participant OBS as Observabilité (SLO)
  DEV->>CI: Étiquette de version sur main
  CI->>CI: Image signée + SBOM (construite une fois)
  CI->>PREP: Déployer, migrations compatibles, essais de fumée
  PREP-->>CI: Verts
  CI->>PROD: Déployer sur 10 % des instances
  PROD->>OBS: Erreurs et latences
  alt SLO tenus pendant 30 min
    CI->>PROD: Étendre à 100 %
  else Budget d'erreur consommé
    CI->>PROD: Retour à la version précédente (< 10 min)
    CI->>DEV: Incident, analyse
  end
  DEV->>PROD: Notes de version publiées aux tenants (US-308)
```
