# ADR-0196 — Historique des échanges avec les partenaires, par demande : chronologie composée à la lecture, bornée au portail

- **Statut** : Accepté — intégré (US-599)
- **Date** : 2026-12-07
- **Exigences** : Devis 8.2, 8.4; addenda 2, Q21 (historique chronologique automatique : qui — utilisateur et
  organisation —, quand, quoi, dans les deux sens; consultable depuis la demande selon les droits; chaque partenaire ne
  voit que ce qui le concerne)
- **S'appuie sur** : ADR-0029 (orientations), ADR-0047 (mandats, messages, signalements), ADR-0080 (pièces partagées),
  ADR-0089 (pièces déposées), ADR-0141 (règles par type de prestataire), ADR-0028 (consentement par finalité)

## Contexte et problème

Chaque échange avec un partenaire est déjà gardé, en ajout seul, par le module qui le porte : la proposition et la
réponse d'une orientation et ses commentaires (demandes), le mandat, ses messages, ses signalements et leur prise en
charge, sa fin (partenaires), les pièces partagées et leur retrait, les pièces déposées et la décision de l'équipe.
Les faits sont là, mais **dispersés** : aucune vue ne les met dans l'ordre pour une demande, aucune ne nomme
l'organisation de l'auteur, et le portail n'en a pas le pendant borné.

## Options envisagées

1. **Table d'historique alimentée à chaque geste** (un événement par échange) : une seconde copie de faits déjà
   gardés, à tenir synchrone dans huit cas d'utilisation; une omission future crée un trou silencieux; écartée.
2. **Lire le journal d'audit** : il dit qui a fait quel acte, mais pas le contenu échangé, et il n'a pas vocation à
   être montré au partenaire; écartée.
3. **Composer la chronologie à la lecture, depuis les faits existants** *(retenue)*.

## Décision

- **Domaine** (`domain/partenaire`) : `HistoriqueDesEchanges`, immuable, compose les faits d'un mandat (messages,
  signalements, partages, dépôts, fin) et reçoit les échanges lus ailleurs (orientation, réponse, commentaires).
  `NatureDEchange` (14 valeurs, liste du logiciel) dit pour chacune la **fonction du portail** qu'elle suppose; la fin
  du mandat n'en suppose aucune. Rien n'est écrit.
- **Côté de chaque échange** : porté par le fait (messages), déduit du geste (la réponse d'une orientation vers un
  partenaire vient de lui, le retrait de l'établissement), et, pour un commentaire d'orientation qui ne le porte pas,
  déduit du compte de l'auteur : un compte rattaché au partenaire — **retraits compris** — est du côté du partenaire.
- **Qui** : le nom d'affichage du compte (l'identifiant de connexion s'il n'est plus lisible) et l'**organisation** :
  le partenaire pour son côté, l'équipe de l'établissement qui suit l'orientation pour l'autre.
- **Établissement** (`GET /api/mandats-partenaires/demandes/{demande}/historique`) : permission
  `partenaires.mandats.consulter`, orientations et mandats que la **portée d'équipe** couvre; les orientations vers
  une équipe interne n'y figurent pas.
- **Portail** (`GET /api/portail-partenaire/orientations/{orientation}/historique`) : depuis une orientation qui lui
  est adressée, ses seuls échanges sur cette demande, aux seules fonctions que son type ouvre.
- **Consentement et durée** : sans consentement de l'usager au partage avec les partenaires — ou, au portail, sur un
  mandat sorti de la durée de son type —, chaque échange reste daté et imputé, **son contenu caché**.
- Deux actes journalisés : `CONSULTER_L_HISTORIQUE_DES_ECHANGES` et `…_AU_PORTAIL`.

## Conséquences

- **Positives** : une seule source de vérité par fait; un nouveau genre d'échange s'ajoute par une valeur de
  `NatureDEchange` et une ligne de composition; la conservation suit celle de chaque fait (calendriers approuvés).
- **Négatives** : la lecture interroge six dépôts (une requête chacun, par lot de mandats); les **modifications d'une
  demande déjà orientée** (Q21, « à confirmer ») et les **disponibilités** déclarées (qui ne portent pas sur une
  demande) n'y figurent pas.
- **Validation** : domaine (`HistoriqueDesEchangesTest`), application (`HistoriqueDesEchangesApplicationTest`), BDD
  sur PostgreSQL (US-424, CE-22 et CE-23), Karma (`historique-des-echanges.spec.ts`, demande, portail), e2e.
