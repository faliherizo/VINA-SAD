# 1. Architecture de solution et logiciel

> Point d'entrée de l'architecture : [00_document_architecture_solution.md](00_document_architecture_solution.md)
> (RACI, principes directeurs, besoins, exigences non fonctionnelles). Vues C4 : [07](07_c4_modele.md);
> niveaux de service : [08](08_disponibilite_continuite_slo.md); déploiement : [09](09_deploiement.md).

> Révision 2026-11-16. Alignée sur la **pile réelle** de `telesoin` (l'analyse précédente proposait
> React, voir errata E-01). Les modules SAD sont des PROPOSITIONS tant que le Devis n'est pas reçu;
> le socle dynamique (tenants, modules, référentiels, rôles) est une exigence du MANDAT.

## 1.1 Principes

| # | Principe | Traduction |
|---|---|---|
| P1 | **Rien de figé** | Seules les capacités sont dans le code; listes, rôles, paramètres, formulaires, workflows, gabarits sont des données de tenant ([06](06_modele_dynamique_parametrage.md)) |
| P2 | **Une plateforme, plusieurs tenants** | Lot 1 Gaspésie et lot 2 Bas-Saint-Laurent = deux tenants d'une même instance (ADR-0001) |
| P3 | **Modules activables par tenant** | Un module inactif n'expose ni écran, ni API, ni permission; ses données subsistent (ADR-0005) |
| P4 | **Le super-admin ne voit aucune donnée de santé** | Permission plateforme hors catalogue tenant; test d'architecture |
| P5 | **Refus par défaut** | Garde unique module + permission + portée côté serveur (§6.3 du modèle dynamique) |
| P6 | **Clean architecture par contexte métier** | `domain` sans framework; ports dans le domaine, adaptateurs en infrastructure; un contexte ne lit jamais les tables d'un autre (port de lecture ou événement) |
| P7 | **Hébergement au Canada** | Production, relève, sauvegardes, journaux, billetterie, outils de soutien (Contrat 10.23.04) |
| P8 | **Réversibilité native** | Export structuré disponible dès la première release, pas en fin de contrat |

## 1.2 Vue de contexte

```mermaid
flowchart LR
  SA((Super-admin<br/>exploitant)) --> P
  TA((Admin du tenant)) --> P
  INT((Intervenants SAD<br/>web + mobile)) --> P
  GES((Gestionnaires)) --> P
  ORG((Organisme public :<br/>audit, sécurité, sortie)) --> P
  P[Plateforme SAD<br/>multi-tenant]
  P <-->|à confirmer Devis| ICLSC[I-CLSC]
  P <-->|à confirmer| DSQ[DSQ / index patient]
  P <-->|à confirmer| RH[Horaires / RH]
  P --> IDP[Fédération d'identité<br/>institutionnelle — option]
  P --> SUP[Billetterie de soutien<br/>hébergée au Canada]
```

## 1.3 Vue logique — contextes métier

```mermaid
flowchart TB
  subgraph UI[Présentation]
    WEB[Angular 21<br/>composants autonomes, signaux,<br/>navigation calculée serveur]
    MOB[Expo / React Native<br/>app usager existante +<br/>app intervenant hors ligne]
  end
  subgraph API[Spring Boot 3.5 — Java 21 — hexagonal]
    GARDE[Garde : session → tenant →<br/>module actif → permission → portée]
    subgraph SOCLE[Socle plateforme]
      PLAT[plateforme<br/>tenants, contrats, modules, modèles]
      IDN[identite<br/>comptes, MFA, rôles dynamiques]
      REF[referentiel<br/>types, valeurs, libellés]
      PAR[parametre]
      ORGA[organisation]
      FORM[formulaire<br/>moteur versionné]
      WFL[workflow<br/>machine à états]
      NOTI[notification]
    end
    subgraph CONF[Conformité]
      AUD[audit inaltérable]
      SEC[evenement-securite]
      REV[reversibilite<br/>export, extraction, destruction]
      SOU[soutien SLA]
      IAG[gouvernance-ia]
    end
    subgraph METIER[Modules métier activables]
      USA[usager]
      SADD[sad-demande]
      SADE[sad-evaluation]
      SADP[sad-plan]
      SADPL[sad-planification]
      SADT[sad-terrain]
      SADN[sad-notes]
      SADS[sad-statistiques]
      DS[dossier-sante — existant]
      TS[telesurveillance — existant]
      IA[ia-assistance — existant,<br/>désactivé par défaut]
    end
  end
  DB[(PostgreSQL 16<br/>RLS par tenant<br/>chiffrement au repos)]
  OBJ[(Stockage objet chiffré<br/>clé par tenant)]
  WEB --> GARDE
  MOB --> GARDE
  GARDE --> SOCLE & CONF & METIER
  METIER --> REF & FORM & WFL & PAR
  SOCLE & CONF & METIER --> DB
  REV --> OBJ
```

## 1.4 Structure du code (par contexte, pas par type technique)

```
telesoin-api/
  telesoin-domain/…/domain/
    plateforme/      Tenant, ContratTenant, CleDeModule, DescripteurDeModule (port), ActivationDeModule
    referentiel/     TypeReferentiel, ValeurReferentiel, AttributSemantique, DepotReferentiels (port)
    identite/        CompteUtilisateur, Role (agrégat, plus d'enum), Permission, AttributionRole
    parametre/  formulaire/  workflow/  organisation/  notification/
    audit/  securite/  reversibilite/  soutien/  gouvernanceia/
    usager/  sad/{demande,evaluation,plan,planification,terrain,notes,statistiques}/
    sante/  mesure/  protocole/  alerte/  …           (existants, migrés vers référentiels)
  telesoin-application/…  un cas d'utilisation = une classe invocable, exigence déclarée
  telesoin-infrastructure/… adaptateurs JPA, web, sécurité, registre de modules
  telesoin-bootstrap/       Liquibase : SCHÉMA seulement (ADR-0009)
telesoin-ui/src/app/
  noyau/            session, garde, navigation (chargée de /api/moi/navigation)
  partage/          ts-selection-referentiel, ts-libelle-referentiel, formulaire-dynamique
  fonctionnalites/  plateforme/ (super-admin), administration/ (tenant), sad/…, existants
telesoin-mobile/    app usager (existante) + profil intervenant (sad-terrain)
```

Règles de dépendance vérifiées par **ArchUnit** : `domain` n'importe ni Spring ni JPA; un contexte
n'importe pas le `domain` d'un autre contexte sauf `partage` et les ports de lecture déclarés;
toute énumération de `domain` figure sur la liste blanche technique.

## 1.5 Vue de déploiement

| Élément | Choix | Justification |
|---|---|---|
| Hébergement | Infonuagique canadien (régions Canada-Centre / Canada-Est) ou centre de données québécois, **désigné nominativement** à l'annexe 7.00 | Contrat 10.23.04; Régie 1.06.02 (rejet si non conforme au dépôt) |
| Environnements | Développement, intégration, acceptation, formation, production; données synthétiques hors production | Annexe 10.23.06 A inclut la préproduction dans la destruction |
| Isolation | Instance applicative partagée, base partagée avec RLS, **clé de chiffrement par tenant** | ADR-0001, 0003, 0015 |
| Disponibilité | 2 zones, base répliquée synchrone dans la même région, relève dans une 2e région canadienne | Taux 10.08 inconnu (Devis); interruption ≥ 5 j = résiliation (13.02 d) |
| Sauvegardes | Chiffrées, au Canada, rétention paramétrable plateforme, test de restauration trimestriel | 10.04, 10.23.04 |
| Conteneurs | Images non privilégiées, système de fichiers en lecture seule (déjà le cas dans `docker-compose.yml`) | Durcissement |
| Observabilité | Journaux techniques **sans** renseignement de santé; métriques SLA; alertes | 10.19, 10.23.02 |

## 1.6 Sécurité applicative (résumé)

Voir [05_securite_donnees_interoperabilite.md](05_securite_donnees_interoperabilite.md). Points
structurants : session serveur `HttpOnly` (existant), MFA TOTP (existant), fédération SAML/OIDC en
option (référentiel plateforme des fournisseurs d'identité), RLS, chiffrement par tenant, journal
d'audit chaîné, aucune donnée de santé dans les journaux techniques, IA désactivée par défaut.

## 1.7 Choix technologiques et décisions

| Sujet | Choix | ADR |
|---|---|---|
| Interface web | Angular 21 (existant, aligné SIGCT) — l'option React est écartée | `telesoin/README.md` §1 |
| Serveur | Spring Boot 3.5, Java 21, hexagonal (existant) | — |
| Base | PostgreSQL 16, Liquibase pour le schéma uniquement | 0003, 0009 |
| Tenancy | Instance unique, `tenant_id` + RLS | 0001, 0002, 0003 |
| Paramétrage | Référentiels génériques + attributs sémantiques | 0004, 0006, 0017 |
| Modules | Descripteurs auto-déclarés, activation par tenant | 0005, 0008 |
| Rôles | Dynamiques, permissions déclarées par module | 0007 |
| Formulaires | Moteur maison versionné (évolution des questionnaires) | 0010 |
| Workflows | Machine à états déclarative interne (pas de Camunda/Flowable) | 0011 |
| Mobile intervenant | Expo, hors ligne | 0012 |
| Audit | Chaînage d'empreintes | 0013 |
| Réversibilité | Paquet JSON Lines + CSV + dictionnaire | 0014 |
| Destruction | Effacement cryptographique + NIST 800-88 | 0015 |
| IA | Module désactivé par défaut + registre | 0016 |

## 1.8 Ce qui dépend du Devis

Taux de disponibilité, RTO/RPO, heures de soutien, interfaces obligatoires (I-CLSC, DSQ…),
formulaires et outils d'évaluation imposés, volumes, échéancier de déploiement. L'architecture
ci-dessus absorbe ces inconnues **par configuration** (modules, référentiels, paramètres) plutôt que
par développement, ce qui est précisément l'objectif du mandat « tout dynamique ».
