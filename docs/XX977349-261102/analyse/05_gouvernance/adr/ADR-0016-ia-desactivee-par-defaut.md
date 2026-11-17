# ADR-0016 — IA en module désactivé par défaut avec registre d'autorisation

- **Statut** : Proposé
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

## Liens

ADR-0005 · US-310 · Contrat 10.26.
