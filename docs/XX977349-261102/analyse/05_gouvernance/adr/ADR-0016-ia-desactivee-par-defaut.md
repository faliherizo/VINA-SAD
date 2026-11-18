# ADR-0016 — IA en module désactivé par défaut avec registre d'autorisation

- **Statut** : Accepté en partie (registre et garde réalisés par FONC-S13 le 2026-11-17; voir « Mise en œuvre »)
- **Date** : 2026-11-16
- **Stories** : US-310, US-104

## Contexte et problème

Contrat 10.26 : demande d'autorisation détaillée (finalité, données, mesures, tiers, lieu), droit de
refus, restriction ou retrait, validation humaine des sorties, responsabilité du fournisseur. Incohérence
I-01 : la clause 10.26.01 contient le texte TGV; le principe d'autorisation préalable découle de
10.26.02-10.26.05. Écart **G-46** : `telesoin` embarque déjà `domain/assistance/AssistantConversationnel`
et `domain/interpretation/InterpreteClinique` (avec `ConsentementALAideAutomatisee`, `RevueProfessionnelle`),
actifs sans autorisation contractuelle.

## Facteurs de décision

- Aucun traitement IA sans autorisation écrite de l'établissement.
- Retrait immédiat possible.
- Traçabilité des usages et des validations humaines.
- Conserver l'actif pour les établissements qui l'autorisent.

## Options envisagées

1. **Module `ia-assistance` (et sous-modules) désactivé par défaut; activation par le super-admin conditionnée à une `AUTORISATION_IA` en vigueur pour le tenant** (retenue).
2. Retirer les fonctions IA du produit soumis.
3. Paramètre global on/off.
4. Activation par l'administrateur du tenant.

## Décision

Option 1. `ActiverUnModule` refuse un module dont le descripteur porte `requiert_autorisation_ia`
sans autorisation en vigueur couvrant la finalité. Le retrait de l'autorisation désactive le module à
la date d'effet. Chaque sortie IA est enregistrée avec la revue professionnelle (validation humaine,
10.26.04 e). Le registre conserve finalité, catégories de données, tiers, lieux de traitement et
référence de l'écrit (SA-07).

Option 4 écartée : l'autorisation est contractuelle (organisme public ↔ fournisseur) et doit être
vérifiée par le fournisseur.

## Conséquences

**Positives** : conformité 10.26 démontrable; actif conservé.
**Négatives** : la démonstration commerciale doit présenter l'IA comme option.

## Conformité

- Test : activation refusée sans autorisation; retrait → `ModuleInactif` sur les API IA.
- Test d'architecture : les adaptateurs IA ne sont appelés que par des cas d'utilisation du module IA.
- E2E : sortie IA non intégrable au dossier sans validation.

## Mise en œuvre (FONC-S13, 2026-11-17)

- **Registre** : `AutorisationIa` (domaine `plateforme`), en ajout seul (Liquibase 042) : écrit de
  l'organisme (référence, date), période de validité (fin incluse), rubriques a) à e) de 10.26.02,
  conditions; restrictions et retraits (10.26.03) consignés comme décisions datées, jamais rétroactives.
  Saisi par l'exploitation (`/api/exploitation/etablissements/{code}/autorisations-ia`), consulté par
  l'administration de l'établissement (`/api/gouvernance-ia`, permission `plateforme.gouvernance-ia.consulter`).
- **Garde** : le descripteur porte `requiertAutorisationIa` (`soumisALAutorisationIa()`), déclaré pour
  `ia-assistance`. `ModulesDuTenant.activer` refuse sans autorisation en vigueur à la date d'effet
  (`AutorisationIaRequise`, 422); `ModulesDuTenant.estActif` exige en plus que le registre permette
  l'usage — la garde des modules (`ModuleInactif`), le menu et l'écran des modules en découlent.
  Le retrait ne ferme pas l'activation : le module reste activé mais n'est plus offert, et une nouvelle
  autorisation inscrite le rend de nouveau offert.
- **Règle de continuité** (décision) : les établissements qui avaient `ia-assistance` actif avant le
  registre (migration 035) n'ont aucune autorisation enregistrée, et aucune n'est fabriquée. Tant que
  leur registre est **vide**, l'usage se poursuit et la situation est signalée
  « actif sans autorisation enregistrée » à l'exploitation et à l'établissement; dès la première
  inscription, le registre gouverne seul. Options écartées : couper l'IA à la migration (rupture de
  service que l'organisme n'a pas demandée) et inscrire une autorisation « présumée » (un faux).
- **Registre des usages** (10.26.04 c) : `PerimetreDeLIa` décrit les systèmes en service à partir des
  beans réellement injectés (signature du moteur, sortie du parc) et des libellés `ia.systeme.*`.
- **Non réalisé** : la vérification que l'autorisation « couvre la finalité » d'un module (une
  autorisation en vigueur vaut pour tous les modules soumis); le test d'architecture « adaptateurs IA
  appelés seulement par le module IA ».
- **Aide à l'interprétation** (2026-11-18) : qualifiée par [ADR-0020](ADR-0020-qualification-aide-interpretation-ia.md)
  — rédigée par un modèle, sa production est gardée par ce registre (sans règle de continuité); rédigée
  par des règles déterministes (défaut), elle n'est pas de l'IA et le registre des usages le dit.

## Liens

ADR-0005 · US-310 · Contrat 10.26.
