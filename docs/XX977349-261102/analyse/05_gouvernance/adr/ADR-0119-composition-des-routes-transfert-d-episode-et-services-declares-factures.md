# ADR-0119 — Professions et prestataires dans les routes, transfert d'un épisode entre équipes, services déclarés facturés

- **Statut** : Proposé
- **Date** : 2026-11-25
- **Exigences** : Devis **6.1** (US-480), FONC-P10 (US-481), Devis **8.5** (US-482)
- **Migration** : aucune

## Contexte et problème

Trois décisions laissées ouvertes : les routes ne distinguaient ni la profession ni le prestataire externe (les
compétences en tenaient lieu); un épisode ne changeait d'équipe qu'en suivant un intervenant (ADR-0058); un service
déclaré hors plan et reconnu (ADR-0081) n'entrait pas dans la facturation, faute de règle de facturation des ententes.

## Options considérées

1. **Réglages de l'établissement, éteints par défaut** — le comportement actuel reste celui de l'établissement qui ne
   décide rien (retenue pour les trois).
2. Coder une règle unique : écartée — la réponse de l'organisme est attendue (questions 6.1 et 9.1).
3. Pour les routes : un second optimiseur par profession — écarté; une **compétence synthétique** suffit : un service
   réservé exige son identifiant, et seule la ressource d'une profession admise le porte (VROOM n'apprend rien).

## Décision

- **Routes (6.1)** : `CompositionDesRoutes` — paramètres `routesParProfession` et `routesSansPrestatairesExternes`
  (module planification, faux par défaut); attribut `professions` (codes séparés par des virgules) des services
  offerts; profession lue au profil, prestataire externe = compte au rôle `ROLE_TS_PARTENAIRE`
  (`AdaptateursDeLaCompositionDesRoutes`).
- **Transfert (FONC-P10)** : `ConfierLesSuivis.transferer` — permission `telesurveillance.suivis.reattribuer`, équipe
  active de l'établissement, différente, motif exigé, historique de l'épisode, journalisé `REATTRIBUER_SUIVI`;
  `POST /api/suivis/{usager}/equipe`; écran « Gestion du suivi » › « Transférer le suivi à une autre équipe ».
- **Services déclarés (8.5)** : `FaitsAvecLesServicesDeclares` décore les faits du rapprochement des factures : si
  `facturerLesServicesDeclares` (module facturation, faux par défaut) est vrai, chaque service déclaré **reconnu** de
  l'usager facturé compte comme service rendu, au service de son mandat (`ServicesDeclaresReconnusJdbc`).

## Conséquences

- Positives : les trois réponses possibles de l'organisme deviennent des réglages, sans livraison.
- Négatives : la profession d'une personne sans profil n'ouvre aucun service réservé; le rôle partenaire est la seule
  marque d'un prestataire externe; un service déclaré reconnu n'apparaît pas comme service rendu ailleurs que dans le
  rapprochement des factures (aucune occurrence ne le porte).
