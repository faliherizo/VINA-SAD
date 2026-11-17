# ADR-0005 — Catalogue de modules auto-déclaré et activation par tenant

- **Statut** : Proposé
- **Date** : 2026-11-16
- **Stories** : US-103, US-104, US-310

## Contexte et problème

Mandat : modules activables / désactivables par tenant depuis l'espace super-admin (DYN-SA-04 à
DYN-SA-06). Écarts **G-05** et **G-06** : `gitnexus query "activer module par établissement"` ne
renvoie aucun flux; l'accès dépend uniquement du rôle (`contexte.exigerUnDes(Role...)` dans chaque cas
d'utilisation, ex. `application/tenant/GererLesEtablissements.java`). Les fonctions IA
(`domain/assistance`, `domain/interpretation`) sont toujours actives, alors que le Contrat 10.26 exige
une autorisation préalable.

## Facteurs de décision

- Ouvert/fermé : ajouter un module sans modifier de liste centrale.
- Le catalogue doit refléter le code déployé (pas de saisie manuelle désynchronisée).
- Dépendances entre modules vérifiées.
- Désactivation sans perte de données (FONC-T06, Contrat 10.09).

## Options envisagées

1. **Bean `DescripteurDeModule` par module, découvert au démarrage et projeté dans `module_catalogue`; activation dans `tenant_module`** (retenue).
2. Catalogue saisi par le super-admin (table éditable).
3. Feature flags d'un service tiers (LaunchDarkly, Unleash).
4. Modules Maven déployés séparément par tenant.

## Décision

Option 1, conforme à [06 §6.2](../../02_architecture/06_modele_dynamique_parametrage.md). Le registre
`RegistreDesModules` (application) agrège les descripteurs, vérifie l'absence de cycle de dépendances
et fait un `upsert` du catalogue au démarrage. `ActiverUnModule` / `DesactiverUnModule` (permission
plateforme) vérifient : dépendances actives à l'activation; aucun module actif dépendant à la
désactivation; schéma de configuration valide. La garde unique (§6.3) refuse avec `ModuleInactif`.

Option 2 écartée : un module saisi sans code correspondant serait activable. Option 3 : service tiers
hors Canada probable (10.23.04) et nouvelle dépendance à faire autoriser (10.13). Option 4 : versions
divergentes par tenant, incompatible TGV.

## Conséquences

**Positives** : modules IA désactivés par défaut et activables seulement après autorisation (ADR-0016);
périmètre de chaque lot ajustable sans livraison.
**Négatives** : chaque cas d'utilisation doit déclarer son module; découpage en modules du code
existant (télésurveillance, dossier de santé, communication) à faire.

## Conformité

- ArchUnit `ToutCasDUtilisationDeclareSonExigence` (module + permission).
- Test : graphe de dépendances acyclique; désactivation refusée si un dépendant est actif.
- E2E : désactiver `telesurveillance` retire le menu et renvoie la page « module indisponible »; la
  réactivation restitue les données à l'identique.

## Liens

ADR-0007, ADR-0008, ADR-0016 · US-103, US-104.
