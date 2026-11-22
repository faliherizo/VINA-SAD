# ADR-0059 — Invitations par courriel au portail partenaire

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **8.6** (notifier les partenaires des nouvelles demandes, modifications, échéances et
  actions requises)
- **Story** : US-424 (lot I, suite)
- **Prolonge** : ADR-0047 (partenaires, mandats et portail; option C3 « envoi par courriel » écartée alors),
  AD-18 (aucun contenu clinique par un canal externe), ADR-0031 (journal technique sans renseignement personnel)
- **Migration** : Liquibase 103

## Contexte et problème

Le lot I (ADR-0047) avise le partenaire **dans son portail** : nouvelles demandes, retraits, fins de mandat,
messages, prises en charge, échéances, fins d'entente, relus des faits (`FilDesAvis`). Rien ne partait hors de la
plateforme : un partenaire qui n'ouvre pas son portail n'apprend pas qu'une demande l'attend. La passerelle
d'envoi existante (`PasserelleDEnvoi`, `EnvoiNotification`) ne connaît que des usagers.

## Facteurs de décision

- Le critère 8.6 dit « notifie » : un avis qu'il faut aller chercher ne notifie pas.
- Un courriel traverse une infrastructure tierce et se lit sur un écran verrouillé : il ne doit rien dire de la
  demande, de l'usager ni du mandat (AD-18), d'autant que le partage avec un partenaire dépend du consentement de
  l'usager (ADR-0028).
- Aucun envoi en double, sans pour autant perdre un avis dont le courriel a échoué.
- Le portail reste la seule lecture du détail, sous les droits du partenaire.

## Options considérées

1. **Invitation neutre, périodique, déclenchée par les avis jamais signalés** (retenue) : chaque heure, sous le
   contexte système de chaque établissement actif où le module « partenaires » est offert, le fil d'avis de chaque
   partenaire actif, joignable par courriel et doté d'un compte de portail actif est relu; s'il porte un avis
   qu'aucune invitation **remise** n'a signalé, une invitation au texte fixe part au courriel de la fiche
   (« Du nouveau vous attend sur votre portail partenaire. »). Elle est consignée, remise ou non, avec les clés
   des avis signalés (nature, référence, instant).
2. Courriel décrivant l'avis (« nouvelle demande d'aide au bain… ») : écartée; contraire à AD-18 et au
   consentement au partage.
3. Envoi à chaque événement, au moment où il survient (orientation, message…) : écartée; il faudrait instrumenter
   chaque module émetteur, et les échéances, qui ne sont pas des événements, échapperaient.
4. Réutiliser `PasserelleDEnvoi` : écartée; son envoi exige un usager et se consigne avec lui — un partenaire n'en
   est pas un.

## Décision

Option 1.

- **Domaine** (`D/partenaire/`) : `InvitationAuPortail` (texte fixe `MESSAGE`, clés d'avis `CleDAvis`, règle
  `aSignaler(fil, déjà signalés)`), ports `CourrierDesPartenaires` et `DepotInvitationsAuPortail`. La clé porte
  l'instant : un second message sur le même mandat est un avis nouveau.
- **Application** : `InviterLesPartenaires`, qui réutilise la composition des avis du portail (`AvisDuPortail`) —
  la même relecture que l'écran, consentement compris.
- **Infrastructure** : `CourrierDesPartenairesSmtp` (sujet et corps fixes, même relais que les usagers, journal
  technique sans adresse), `DepotInvitationsAuPortailJdbc`; tables `invitation_au_portail` et
  `invitation_au_portail_avis` en ajout seul (Liquibase 103); `OrdonnanceurDesInvitationsAuPortail` (chaque heure,
  sous verrou ShedLock).
- Sans canal « courriel » configuré (`telesoin.notifications.canal`), le courrier se dit indisponible : rien n'est
  tenté ni consigné.

## Conséquences

- Positives : 8.6 démontrable de bout en bout — l'avis au portail, et l'invitation qui y mène; un même avis
  n'invite qu'une fois; un courriel rejeté se voit à la table et se retente au passage suivant.
- Négatives : jusqu'à une heure entre le fait et l'invitation; une adresse durablement invalide est retentée
  chaque heure tant que la fiche n'est pas corrigée (une ligne par tentative).
- Hors portée : SMS et téléphonie (contrat d'opérateur, comme pour les usagers); préférences d'envoi par
  partenaire (fréquence, désabonnement).

## Décisions à faire valider

1. Le courriel de la **fiche** du partenaire (et non celui de chaque compte de portail) est-il le bon destinataire?
2. Une invitation par heure au plus, tant qu'un avis est nouveau : fréquence acceptable?
