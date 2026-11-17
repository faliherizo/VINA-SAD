# 4. Processus BPMN 2.0 — tableaux standard

> Révision 2026-11-16. Colonnes : **#** · **Couloir** (participant ou rôle) · **Élément BPMN** ·
> **Action utilisateur / système** · **Écran** (maquette, voir [maquettes_pages.md](../04_maquettes/maquettes_pages.md)) ·
> **Données** (L = lecture, É = écriture) · **Garde** (module + permission) · **Suite**.
> Les noms de rôles sont des **exemples de modèle** : les rôles réels sont créés par chaque tenant (US-204);
> la garde référence des **permissions**, qui, elles, sont stables.
> Force : P1-P4 MANDAT · P5-P9 PROPOSITION (Devis) · P10-P12 SOURCE.

## 4.0 Conventions

| Élément | Notation | Usage |
|---|---|---|
| Événement de début / fin | ○ / ◉ | Un par flux; fin d'erreur ⊗ pour les refus |
| Tâche utilisateur | ▭👤 | Action humaine dans un écran |
| Tâche de service | ▭⚙ | Traitement serveur |
| Tâche d'envoi / réception | ▭✉ | Message entre pools (organisme ↔ fournisseur) |
| Passerelle exclusive / parallèle | ◇X / ◇+ | Choix unique / branches simultanées |
| Événement minuterie | ◷ | Uniquement pour un délai contractuel ou un **paramètre** de tenant |
| Événement intermédiaire d'erreur | ⚡ | Erreur typée (ex. `ModuleInactif`) |

## 4.0b Diagrammes BPMN 2.0 (vue visuelle)

> Notation : `((…))` événement de début · `(((…)))` événement de fin · rectangle arrondi = tâche
> (👤 utilisateur, ⚙ service, ✉ envoi) · losange = passerelle exclusive · `{{…}}` minuterie.
> Chaque couloir (`subgraph`) est un participant ou un rôle; les flux pointillés sont des flux de
> message entre pools. Les tableaux qui suivent détaillent écrans, données et permissions.

### P1 — Ouvrir un tenant

```mermaid
flowchart LR
  subgraph SA[Couloir : Super-admin]
    s0((Bon de commande reçu)) --> t1(👤 Inscrire le tenant<br/>code, région, contrat)
    t3(👤 Choisir un modèle<br/>et simuler) --> g2{Confirmer?}
    g2 -- non --> t3
    t5(👤 Activer les modules) --> t6(👤 Inviter l'administrateur)
    t8(👤 Passer « actif ») --> e0(((Tenant ouvert)))
  end
  subgraph SYS[Couloir : Système]
    g1{Code unique,<br/>région active?} -- oui --> t2(⚙ Créer en « préparation »)
    g1 -- non --> e1(((Refus motivé)))
    t4(⚙ Appliquer le modèle<br/>idempotent)
  end
  subgraph TA[Couloir : Admin du tenant]
    t7(👤 Accepter l'invitation<br/>mot de passe + TOTP)
  end
  t1 --> g1
  t2 --> t3
  g2 -- oui --> t4 --> t5
  t6 -. invitation .-> t7
  t7 --> t8
```

### P5 — Demande de services SAD (proposition)

```mermaid
flowchart LR
  subgraph REF[Pool : Référent externe]
    s0((Besoin de services))
  end
  subgraph AG[Couloir : Agent d'accueil]
    t1(👤 Rechercher / créer l'usager) --> t2(👤 Saisir la demande<br/>source, programme, priorité)
    t5(👤 Demander un complément)
  end
  subgraph SYS[Couloir : Système]
    t3(⚙ Démarrer le cycle de vie<br/>échéance = délai cible)
    tm{{Échéance dépassée}} --> t9(⚙ Alerter le gestionnaire)
  end
  subgraph TRI[Couloir : Professionnel au triage]
    t4(👤 Vérifier complétude<br/>et admissibilité) --> g1{Complète?}
    g1 -- oui --> g2{Admissible?}
    g2 -- non --> t6(👤 Refuser avec motif) --> e1(((Demande refusée)))
  end
  subgraph CH[Couloir : Chef d'équipe]
    t7(👤 Accepter, assigner équipe<br/>et intervenant pivot) --> g3{Place disponible?}
    g3 -- oui --> e0(((Épisode ouvert → P6)))
    g3 -- non --> t8(⚙ Liste d'attente)
  end
  s0 -. référence .-> t1
  t2 --> t3 --> t4
  g1 -- non --> t5 -. demande .-> s0
  g2 -- oui --> t7
  t8 --> tm
  t9 --> t7
```

### P8 — Visite à domicile et documentation (proposition)

```mermaid
flowchart LR
  subgraph INT[Couloir : Intervenant]
    s0((Début de journée)) --> t1(👤 Télécharger la tournée) --> t2(👤 Marquer « commencée »)
    t2 --> g1{Usager présent?}
    g1 -- oui --> t3(👤 Documenter la visite) --> t4(👤 Saisir les statistiques)
    g1 -- non --> t5(👤 Motif de visite non réalisée)
    t8(👤 Résoudre le conflit) 
    t9(👤 Signer la note)
  end
  subgraph MOB[Couloir : Application mobile]
    t6(⚙ Synchroniser au retour du réseau)
  end
  subgraph SRV[Couloir : Serveur]
    g2{Conflit de version?}
    g3{Cosignature requise?<br/>attribut de profession}
    tm{{Délai de verrouillage}} --> e0(((Note verrouillée)))
  end
  subgraph COS[Couloir : Cosignataire]
    t10(👤 Cosigner)
  end
  t4 & t5 --> t6 --> g2
  g2 -- oui --> t8 --> t6
  g2 -- non --> t9 --> g3
  g3 -- oui --> t10 --> tm
  g3 -- non --> tm
```

### P11 — Sortie de contrat (source contractuelle)

```mermaid
flowchart LR
  subgraph SA[Pool : Fournisseur — super-admin]
    s0((Expiration du contrat)) --> t1(👤 Passer le tenant « en clôture »)
    t2(⚙ Produire le paquet de réversibilité)
    tm1{{Expiration + 30 j}}
    t5(👤 Lancer la destruction<br/>double approbation) --> t6(⚙ Effacer partout<br/>détruire la clé du tenant)
    t6 --> t7(⚙ Vérifier la non-récupérabilité) --> t8(✉ Transmettre l'attestation)
    tm2{{Fin + 60 j}}
    t8 --> e0(((Tenant clôturé<br/>journaux d'effacement 3 ans)))
  end
  subgraph ORG[Pool : Organisme public]
    t3(👤 Télécharger et vérifier) --> g1{Complet?}
  end
  t1 --> t2 --> tm1
  t2 -. paquet .-> t3
  g1 -- non --> t2
  g1 -- oui --> t5
  t8 -. attestation .-> ORG
  t8 --- tm2
```

## P1 — Ouvrir un tenant (super-admin) · US-101, US-102, US-106

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 1.01 | Super-admin | ○ Début | Bon de commande / avis d'adjudication reçu | — | — | — | 1.02 |
| 1.02 | Super-admin | ▭👤 | Saisir code, nom, région d'hébergement (liste plateforme), contrat (AO, lot, début, durée, options) | SA-01 → formulaire | É tenant, contrat_tenant | plateforme · `plateforme.administrer` | 1.03 |
| 1.03 | Système | ◇X | Code unique et région active? | — | L tenant, valeur_referentiel | — | 1.04 / ⊗ |
| 1.04 | Système | ▭⚙ | Créer le tenant à l'état initial du workflow `etat-tenant` (« en préparation ») | — | É tenant, workflow_instance, audit | — | 1.05 |
| 1.05 | Super-admin | ▭👤 | Choisir un modèle et lancer la **simulation** | SA-02 / SA-04 | L modele_parametrage | idem | 1.06 |
| 1.06 | Système | ▭⚙ | Calculer le rapport : à créer / présent / conflit | SA-04 | L tables de paramétrage | — | 1.07 |
| 1.07 | Super-admin | ◇X | Confirmer? | SA-04 | — | — | 1.08 / 1.05 |
| 1.08 | Système | ▭⚙ | Appliquer (idempotent) | — | É référentiels, rôles, paramètres, formulaires, workflows, application_modele | — | 1.09 |
| 1.09 | Super-admin | ▭👤 | Activer les modules contractuels (→ P2) | SA-02 onglet Modules | É tenant_module | idem | 1.10 |
| 1.10 | Super-admin | ▭👤 | Inviter le premier administrateur du tenant | SA-02 onglet Administrateurs | É compte, attribution_role (rôle modèle « Administration ») | idem | 1.11 |
| 1.11 | Admin tenant | ▭👤 | Accepter l'invitation, définir mot de passe et TOTP | Connexion | É compte, second_facteur | — | 1.12 |
| 1.12 | Super-admin | ▭👤 | Passer le tenant à « actif » | SA-02 | É workflow_instance, audit | idem | 1.13 |
| 1.13 | Système | ◉ Fin | Tenant ouvert | — | — | — | — |

## P2 — Activer / désactiver un module · US-103, US-104

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 2.01 | Super-admin | ○ | Demande d'activation (bon de commande, demande de l'établissement) | — | — | — | 2.02 |
| 2.02 | Super-admin | ▭👤 | Consulter le catalogue : description, dépendances, permissions, référentiels fournis | SA-03 | L module_catalogue | `plateforme.administrer` | 2.03 |
| 2.03 | Super-admin | ▭👤 | Basculer l'interrupteur, choisir la date d'effet, saisir la configuration (formulaire généré du schéma) | SA-02 onglet Modules | — | idem | 2.04 |
| 2.04 | Système | ◇X | Activation : dépendances actives? Désactivation : aucun module actif dépendant? | — | L tenant_module | — | 2.05 / 2.07 |
| 2.05 | Système | ◇X | Configuration valide contre le schéma? | — | — | — | 2.06 / 2.07 |
| 2.06 | Système | ▭⚙ | Enregistrer, émettre `ModuleActive`/`ModuleDesactive`, invalider navigation et permissions | — | É tenant_module, audit | — | 2.08 |
| 2.07 | Système | ⚡ → ▭👤 | Afficher l'erreur typée et la correction attendue (« activer d'abord … ») | SA-02 | — | — | 2.03 |
| 2.08 | Système | ◷ | À la date d'effet : module visible / masqué pour les utilisateurs du tenant | — | — | — | 2.09 |
| 2.09 | Admin tenant | ▭👤 | (Activation) Compléter les référentiels et rôles du module | TA-01, TA-03 | É valeurs, rôles | `referentiel.administrer` | ◉ |

## P3 — Administrer un référentiel (admin du tenant) · US-202, US-203

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 3.01 | Admin tenant | ○ | Besoin d'une nouvelle valeur ou d'une modification | — | — | — | 3.02 |
| 3.02 | Admin tenant | ▭👤 | Ouvrir la liste des référentiels des modules actifs, filtrer par module | TA-01 | L type_referentiel ∩ modules actifs | `referentiel.administrer` | 3.03 |
| 3.03 | Admin tenant | ◇X | Ajout unitaire, modification, désactivation ou import CSV? | TA-02 | — | — | 3.04 / 3.06 / 3.08 / 3.10 |
| 3.04 | Admin tenant | ▭👤 | Saisir code, libellés fr/en, ordre, parent, validité, attributs sémantiques (formulaire généré du schéma), codes externes | TA-02 | — | idem | 3.05 |
| 3.05 | Système | ▭⚙ | Valider (unicité, schéma, parent du bon type) et enregistrer avec historique | — | É valeur, libellé, historique, audit | — | 3.12 |
| 3.06 | Admin tenant | ▭👤 | Modifier libellé / ordre / attributs | TA-02 | — | idem | 3.07 |
| 3.07 | Système | ▭⚙ | Contrôle de version optimiste; nouvelle version | — | É | — | 3.12 |
| 3.08 | Admin tenant | ▭👤 | Désactiver (avec date de fin) | TA-02 dialogue | — | idem | 3.09 |
| 3.09 | Système | ▭⚙ | Retirer des listes de saisie; conserver l'affichage historique; DELETE interdit si référencée | — | É | — | 3.12 |
| 3.10 | Admin tenant | ▭👤 | Téléverser un CSV, lire l'aperçu (lignes valides / erreurs) | TA-02 import | — | idem | 3.11 |
| 3.11 | Admin tenant | ◇X | Appliquer? | — | É lot | — | 3.12 / ◉ |
| 3.12 | Système | ▭⚙ | Émettre `ReferentielModifie`, invalider le cache (tenant, type) | — | — | — | 3.13 |
| 3.13 | Intervenant | ▭👤 | Voir la valeur dans toute liste qui utilise ce type | Tout écran | L API référentiel | module du type actif | ◉ |

## P4 — Définir un rôle et l'attribuer · US-204

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 4.01 | Admin tenant | ○ | Nouvel emploi / nouveau profil d'accès | — | — | — | 4.02 |
| 4.02 | Admin tenant | ▭👤 | Créer le rôle : libellés, permissions groupées par module actif (sensibles signalées), `consomme_licence` | TA-03 | É role, role_permission | `role.administrer` | 4.03 |
| 4.03 | Système | ◇X | Permissions toutes dans des modules actifs, aucune permission plateforme? | — | — | — | 4.04 / ⊗ |
| 4.04 | Admin tenant | ▭👤 | Attribuer à un compte avec portée (tenant / unité / relation de soins) et dates | Administration des comptes | É attribution_role | `compte.administrer` | 4.05 |
| 4.05 | Système | ◇X | Plafond de licences du contrat atteint? | — | L bon_de_commande | — | 4.06 / ⊗ |
| 4.06 | Système | ▭⚙ | Enregistrer, auditer; prise d'effet à la prochaine requête | — | É audit | — | ◉ |

## P5 — Demande de services SAD · US-401, US-402 (PROPOSITION)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 5.01 | Référent (hôpital, GMF, usager, proche) | ○ ✉ | Transmettre une demande (canal = référentiel `source-demande`) | — | — | — | 5.02 |
| 5.02 | Agent d'accueil | ▭👤 | Rechercher l'usager (NAM, nom, naissance); créer ou rapprocher | SAD-02 | L/É usager | `sad-demande` · `demande.creer` | 5.03 |
| 5.03 | Agent d'accueil | ▭👤 | Saisir la demande : formulaire publié du contexte « demande », programme, priorité | SAD-01 | É demande, formulaire_instance | idem | 5.04 |
| 5.04 | Système | ▭⚙ | Démarrer le workflow `demande-sad`; échéance = attribut `delai_cible` de la priorité | — | É workflow_instance | — | 5.05 |
| 5.05 | Professionnel au triage | ▭👤 | Vérifier complétude et admissibilité | SAD-01 | L | `demande.trier` | 5.06 |
| 5.06 | Professionnel au triage | ◇X | Complète? Admissible? | — | — | — | 5.07 / 5.08 / 5.09 |
| 5.07 | Agent d'accueil | ▭👤 ✉ | Demander un complément au référent | SAD-01 | É tâche | `demande.creer` | ◷ délai paramétré → 5.05 |
| 5.08 | Professionnel au triage | ▭👤 | Refuser avec motif (référentiel `motif-refus-demande`), informer | SAD-01 | É transition | `demande.trier` | ◉ |
| 5.09 | Chef d'équipe | ▭👤 | Accepter, assigner équipe et intervenant pivot (ou liste d'attente) | SAD-01 | É episode_sad | `demande.assigner` | 5.10 |
| 5.10 | Système | ◇X | Disponibilité immédiate? | — | — | — | P6 / 5.11 |
| 5.11 | Système | ◷ | Liste d'attente : alerte au gestionnaire si l'échéance de priorité est dépassée | SAD-08 | L | — | 5.09 |

## P6 — Évaluation et plan d'intervention · US-403, US-404 (PROPOSITION)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 6.01 | Intervenant pivot | ○ | Épisode ouvert | — | — | — | 6.02 |
| 6.02 | Intervenant pivot | ▭👤 | Planifier la visite d'évaluation (→ P7) | SAD-05 | É visite | `visite.planifier` | 6.03 |
| 6.03 | Intervenant pivot | ▭👤 | Remplir l'outil d'évaluation (formulaire publié, ex. OEMC) | SAD-03 | É formulaire_instance | `sad-evaluation` · `evaluation.saisir` | 6.04 |
| 6.04 | Intervenant pivot | ▭👤 | Signer l'évaluation | SAD-03 | É signature | `evaluation.signer` | 6.05 |
| 6.05 | Équipe interdisciplinaire | ◇+ | Évaluations disciplinaires en parallèle (ergothérapie, travail social…) | SAD-03 | É | idem | 6.06 |
| 6.06 | Intervenant pivot | ▭👤 | Rédiger le PI/PII : besoins, objectifs, moyens, responsables, échéances | SAD-04 | É plan, objectifs, moyens | `sad-plan` · `plan.rediger` | 6.07 |
| 6.07 | Usager / proche | ▭👤 | Prendre connaissance et consentir (signature ou mention) | SAD-04 | É signature | `plan.faire-signer` | 6.08 |
| 6.08 | Système | ◷ | Révision à l'échéance (paramètre `plan.frequence-revision`) | — | É tâche | — | 6.06 |
| 6.09 | Système | ◉ | Plan en vigueur → génère les besoins de visites | — | — | — | P7 |

## P7 — Planification et affectation des visites · US-405 (PROPOSITION)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 7.01 | Coordonnateur | ○ | Besoin de visite (plan, demande, ponctuel) | — | — | — | 7.02 |
| 7.02 | Coordonnateur | ▭👤 | Ouvrir l'agenda de l'équipe (jour / semaine), filtres par unité et type d'intervention | SAD-05 | L visites, affectations | `sad-planification` · `visite.planifier` | 7.03 |
| 7.03 | Coordonnateur | ▭👤 | Créer la visite : type (référentiel), durée (défaut = paramètre), récurrence, intervenant | SAD-05 | — | idem | 7.04 |
| 7.04 | Système | ◇X | Conflit d'horaire, compétence requise absente, hors territoire? | — | L | — | 7.05 / 7.06 |
| 7.05 | Coordonnateur | ▭👤 | Choisir une autre plage ou forcer avec motif (référentiel `motif-derogation`) | SAD-05 | — | `visite.forcer` | 7.06 |
| 7.06 | Système | ▭⚙ | Enregistrer, notifier l'intervenant (gabarit de notification) | — | É visite, affectation, notification | — | 7.07 |
| 7.07 | Intervenant | ▭👤 | Consulter sa tournée (→ P8) | SAD-06 | L | `tournee.consulter` | 7.08 |
| 7.08 | Coordonnateur | ◇X | Annulation / remplacement? | SAD-05 | É motif-annulation | `visite.planifier` | 7.03 / ◉ |

## P8 — Visite à domicile et documentation · US-406, US-407, US-408 (PROPOSITION)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 8.01 | Intervenant | ○ | Début de journée | — | — | — | 8.02 |
| 8.02 | Intervenant | ▭👤 | Télécharger la tournée (paquet hors ligne) | SAD-06 | L tournée, référentiels, formulaires | `sad-terrain` · `tournee.consulter` | 8.03 |
| 8.03 | Intervenant | ▭👤 | Arrivée : marquer « commencée » (horodatage local) | SAD-06 | É locale | idem | 8.04 |
| 8.04 | Intervenant | ◇X | Usager présent? | SAD-06 | — | — | 8.05 / 8.10 |
| 8.05 | Intervenant | ▭👤 | Documenter la visite (formulaire de note, observations, actes) | SAD-06 / SAD-07 | É locale | `note.rediger` | 8.06 |
| 8.06 | Intervenant | ▭👤 | Saisir les statistiques (type d'intervention, durée) | SAD-06 | É locale | `statistique.saisir` | 8.07 |
| 8.07 | Système (mobile) | ▭⚙ | Synchroniser dès que le réseau revient (idempotent, par élément) | — | É serveur | — | 8.08 |
| 8.08 | Système | ◇X | Conflit de version? | — | — | — | 8.09 / 8.11 |
| 8.09 | Intervenant | ▭👤 | Résoudre le conflit guidé | SAD-06 | É | idem | 8.07 |
| 8.10 | Intervenant | ▭👤 | Visite non réalisée : motif (référentiel), replanification demandée | SAD-06 | É | `note.rediger` | 8.07 |
| 8.11 | Intervenant | ▭👤 | Signer la note | SAD-07 | É signature | `note.signer` | 8.12 |
| 8.12 | Système | ◇X | Attribut `requiert_cosignature` de la profession? | — | — | — | 8.13 / 8.14 |
| 8.13 | Cosignataire | ▭👤 | Cosigner (tâche reçue) | SAD-07 | É signature | `note.cosigner` | 8.14 |
| 8.14 | Système | ◷ | Verrouillage après `note.delai-verrouillage` | — | É | — | ◉ |

## P9 — Fin d'épisode et transfert · US-411 (PROPOSITION)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 9.01 | Intervenant pivot | ○ | Objectifs atteints, décès, hébergement, déménagement, refus… | — | — | — | 9.02 |
| 9.02 | Intervenant pivot | ◇X | Fin ou transfert? | SAD-02 | — | — | 9.03 / 9.05 |
| 9.03 | Intervenant pivot | ▭👤 | Clore : motif (référentiel `motif-fin-episode`), note de fin | SAD-02 | É fin_episode | `sad-fin` · `episode.clore` | 9.04 |
| 9.04 | Système | ▭⚙ | Annuler les visites futures, clore les tâches, transition vers un état `est_terminal` | — | É | — | ◉ |
| 9.05 | Intervenant pivot | ▭👤 | Transférer vers une autre équipe ou un autre territoire du même tenant | SAD-02 | É episode (équipe) | `episode.transferer` | 9.06 |
| 9.06 | Chef d'équipe receveur | ▭👤 | Accepter et assigner un nouvel intervenant pivot | SAD-01 | É | `demande.assigner` | ◉ |

## P10 — Événement de sécurité · US-306 (SOURCE Contrat 10.23.05)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 10.01 | Supervision fournisseur | ○ | Alerte ou signalement interne | — | — | — | 10.02 |
| 10.02 | Responsable sécurité | ▭👤 | Ouvrir l'événement, qualifier, identifier tenants et renseignements touchés | CO-03 | É evenement_securite | plateforme · `securite.gerer` | 10.03 |
| 10.03 | Système | ▭⚙ | Préserver les preuves, horodater | — | É | — | 10.04 |
| 10.04 | Responsable sécurité | ▭✉ | **Signaler immédiatement** à chaque organisme touché (6 rubriques) | CO-03 | — | idem | 10.05 |
| 10.05 | Organisme public | ▭👤 | Recevoir, consulter, donner des instructions | CO-03 (vue tenant) | L | `securite.consulter` | 10.06 |
| 10.06 | Responsable sécurité | ▭👤 | Enquêter, contenir, atténuer; compléter au fil de l'eau | CO-03 | É | `securite.gerer` | 10.07 |
| 10.07 | Responsable sécurité | ▭✉ | Transmettre le rapport post-événement (causes, actions, mesures) | CO-03 | É | idem | 10.08 |
| 10.08 | Organisme public | ◇X | Accepter ou exiger un suivi | CO-03 | É | `securite.consulter` | ◉ / 10.06 |

## P11 — Sortie de contrat : extraction et destruction · US-304, US-305 (SOURCE 10.06, 10.23.06)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 11.01 | Super-admin | ○ | Expiration, résiliation ou non-exercice d'option | — | L contrat_tenant | — | 11.02 |
| 11.02 | Super-admin | ▭👤 | Passer le tenant « en clôture » (sessions limitées à l'export) | SA-06 | É workflow tenant | `plateforme.administrer` | 11.03 |
| 11.03 | Système | ▭⚙ + ◷ | Produire le paquet de réversibilité; échéance **expiration + 30 j** | — | É operation_reversibilite | — | 11.04 |
| 11.04 | Organisme public | ▭👤 | Télécharger, vérifier manifeste et complétude | CO-02 | L | `export.recevoir` | 11.05 |
| 11.05 | Organisme public | ◇X | Complet? | CO-02 | — | — | 11.06 / 11.03 |
| 11.06 | Super-admin | ▭👤 | Lancer la destruction (portée exhaustive annexe 10.23.06 A) | SA-06 | — | `plateforme.detruire` (double approbation) | 11.07 |
| 11.07 | Système | ◇+ | Effacer base, répliques, sauvegardes, caches, préproduction, conteneurs, billetterie; détruire la clé du tenant | — | É journal_effacement | — | 11.08 |
| 11.08 | Système | ▭⚙ | Vérifier la non-récupérabilité | — | — | — | 11.09 |
| 11.09 | Super-admin | ▭✉ + ◷ | Transmettre l'attestation signée et les engagements — **fin + 60 j** | SA-06 | É | idem | 11.10 |
| 11.10 | Système | ◉ | Tenant « clôturé »; journal d'effacement conservé **3 ans** | — | — | — | — |

## P12 — Demande de soutien · US-307 (SOURCE 10.19)

| # | Couloir | Élément | Action | Écran | Données | Garde | Suite |
|---|---|---|---|---|---|---|---|
| 12.01 | Utilisateur de l'organisme | ○ ▭👤 | Décrire le problème suffisamment pour orienter l'intervention | CO-04 | É demande_soutien | `soutien.demander` | 12.02 |
| 12.02 | Soutien fournisseur | ▭👤 | Attribuer la priorité 1-4 selon gravité et impact | CO-04 | É priorite_id | plateforme · `soutien.traiter` | 12.03 |
| 12.03 | Système | ◷ | Délai de réponse : P1/P2 30 min (3 h hors heures), P3 12 h, P4 48 h | — | — | — | 12.04 |
| 12.04 | Soutien | ▭👤 | Rappel du technicien (fin du délai de réponse) | CO-04 | É reponse_a | idem | 12.05 |
| 12.05 | Utilisateur | ◇X | Contester la priorité? → directeur du soutien | CO-04 | — | — | 12.06 |
| 12.06 | Système | ◷ | Délai de résolution : P1/P2 3 h, P3 12 h, P4 48 h | — | — | — | 12.07 |
| 12.07 | Soutien | ▭👤 | Correction ou contournement acceptable appliqué avec succès | CO-04 | É resolution_a, mode | idem | ◉ |

## 4.13 Matrice des actions utilisateurs par rôle de modèle

| Action | Super-admin | Admin tenant | Gestionnaire | Coordonnateur | Intervenant | Agent d'accueil | Auditeur organisme |
|---|:-:|:-:|:-:|:-:|:-:|:-:|:-:|
| Inscrire / suspendre / clore un tenant | ✔ | | | | | | |
| Activer / désactiver un module | ✔ | | | | | | |
| Gérer modèles de paramétrage | ✔ | | | | | | |
| Gérer référentiels, paramètres, formulaires, workflows | | ✔ | | | | | |
| Gérer rôles et comptes | | ✔ | | | | | |
| Recevoir / trier une demande | | | | | | ✔ / triage | |
| Évaluer, planifier le PI | | | | | ✔ | | |
| Planifier les visites | | | | ✔ | | | |
| Documenter, signer une visite | | | | | ✔ | | |
| Consulter tableaux de bord | | | ✔ | ✔ | | | |
| Consulter journal d'audit, événements de sécurité, exports | | ✔ (export) | | | | | ✔ |
| Données de santé | **✘ jamais** | ✘ (sauf rôle clinique) | selon rôle | selon rôle | ✔ portée | ✔ portée | journaux seulement |
