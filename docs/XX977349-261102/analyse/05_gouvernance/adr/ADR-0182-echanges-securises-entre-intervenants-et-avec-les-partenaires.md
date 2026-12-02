# ADR-0182 — Échanges sécurisés entre intervenants et avec les partenaires : discussions de groupe et à deux, pièces, appels

- **Statut** : Accepté (2026-12-01); réalisation : US-581.
- **Date** : 2026-12-01
- **Exigences** : Devis 10.1, 8.4, 8.6; addenda 1, **Q35** (« les communications sécurisées entre intervenants, et entre
  intervenants et partenaires, doivent être soutenues; Teams n'est pas imposé »)
- **S'appuie sur** : la messagerie et les appels existants de Télésoin (`domain/communication` : `Conversation`,
  `Message`, `SessionAppel`, relais média LiveKit, `EmetteurJetonMedia`), l'antivirus et l'entrepôt des pièces
  (ADR-0061, ADR-0094), le cloisonnement par établissement (ADR-0090), le portail partenaire (ADR-0047, ADR-0178)
- **Modèle repris** : le module `communication` de VINA Urgences-Santé (`~/project/urgences-sante`,
  `backend-java/.../communication`, son ADR 0072) — même produit VINA, même architecture hexagonale

## Contexte et problème

La messagerie de Télésoin relie l'équipe et la **personne suivie** (fil par épisode) et les mandats des partenaires;
elle n'offre **aucun fil entre intervenants** : pas de discussion d'équipe, pas d'échange à deux entre collègues, pas
d'appel de groupe. L'addenda (Q35) l'exige, et précise que Teams n'est pas imposé : la solution doit l'offrir elle-même,
avec la sécurité d'un dossier de santé (renseignements cliniques, journal, cloisonnement), et l'ergonomie que les
personnes connaissent des messageries grand public (groupes, discussions, appels, documents).

## Options envisagées

1. **Renvoyer vers Teams ou un outil tiers.** Écartée : Q35 ne l'impose pas, et des renseignements de santé
   sortiraient de l'établissement, hors du journal et du cloisonnement.
2. **Étendre le fil de l'usager** aux intervenants entre eux. Écartée : ce fil porte le dossier de la personne suivie;
   y mêler les échanges d'équipe brouillerait qui voit quoi, et la règle de visibilité de l'épisode.
3. **Un module d'échanges d'équipe** (retenue), transposé du module éprouvé d'Urgences-Santé : groupes, fils à deux,
   messages à cycle de vie, réactions fermées, pièces analysées, appels à deux et de groupe — branché sur l'antivirus,
   l'entrepôt, le relais média et le journal de Télésoin.

## Décision

1. **Groupes** : chaque **équipe** de l'organisation a son groupe, dont les membres suivent l'équipe (pas de
   double saisie); des **groupes transverses** se créent par un responsable (comité, garde, projet), avec des
   modérateurs; un **partenaire** (compte rattaché d'un partenaire actif, ADR-0047) peut être membre d'un groupe
   transverse que l'établissement ouvre, et seulement de celui-là.
2. **Fil à deux unique** entre deux comptes de l'établissement (`POST …/directe` rend le fil actif ou le crée); un fil
   archivé ne se rouvre pas, un nouveau naît.
3. **Visibilité jugée une fois** (`dansLaPortee`) : fil, non-lus, recherche, réactions et pièces passent par la même
   règle; un fil où l'on ne participe pas répond **introuvable** (404), jamais interdit. Réponse privée à un message :
   l'`Adresse` voyage avec le message.
4. **Cycle de vie du message** : envoyé → reçu (accusé à la relève des avis) → lu; modifié par l'auteur, versions
   gardées; supprimé par l'auteur ou un modérateur, la place reste (« supprimé par … le … »). **Réactions** : ensemble
   fermé (`pouce`, `fait`, `merci`, `regarde`), basculées, journalisées.
5. **Pièces** : analysées par l'antivirus **avant** toute écriture, rangées dans l'entrepôt chiffré par établissement
   (ADR-0061); un renseignement de santé n'est pas versé au dossier par l'échange — le verser reste un geste du dossier.
6. **Appels** : à deux (existant, `SessionAppel`) et **de groupe** (session : invités, présents, depuis quand; le dernier
   qui part termine; « manqué » si personne n'a rejoint; une sonnerie expire), voix et vidéo par le relais média
   existant (LiveKit, jeton court, ADR des appels), jamais enregistrés sauf politique explicite.
7. **Journal** : chaque geste est consigné (qui, quoi, quel fil), **jamais le texte**; tables cloisonnées (RLS),
   exportées et détruites avec l'établissement; conservation réglable (catégorie de conservation).
8. **Interface** : écran E16 de la refonte (ADR-0181) — liste des discussions (groupes, à deux), fil, compositeur avec
   pièce, réactions, appel; mobile de l'intervenant ensuite.

## Conséquences

- Q35 passe de ✅ (à tort) à 🛠️ jusqu'à US-581, puis ✅.
- La messagerie avec l'usager reste telle quelle (non exigée, Q35; module retirable, ADR-0167).
- Ce qui reste externe : aucun; la téléphonie publique n'est pas visée.
