# ADR-0182 — Échanges sécurisés entre intervenants et avec les partenaires : discussions de groupe et à deux, pièces, appels

- **Statut** : Accepté (2026-12-01); **réalisé** par US-581 (2026-12-01), à vérifier à la passe finale — écarts ci-dessous.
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

## Réalisation (US-581, 2026-12-01)

- **Domaine** (`domain/communication/echanges`, sous-paquet du module « communication » : il s'active et se retire
  avec lui, sans se mêler au fil de l'usager) : `Fil` (natures `EQUIPE`, `TRANSVERSE`, `A_DEUX`; participations
  datées; `dansLaPortee`; gestion par les modérateurs, dernier modérateur gardé; `filADeux`; archivage), `Adresse`,
  `MessageDEchange` (versions, suppression qui garde la place), `Reaction` (fermée), `LectureDesEchanges`
  (réactions, acheminement reçu/lu, non-lus, aperçu, recherche), `PieceDEchange` et `FormatDePiece` (reconnu au
  contenu), `AppelDeFil` (invités, présents, fin par le dernier, manqué, sonnerie expirée — instant en paramètre);
  ports `DepotEchanges`, `DepotAppelsDeFil`, `EntrepotDesPiecesDEchange`, `PartenairesDesEchanges`;
  `EmetteurJetonMedia.emettrePourLaSalle` (jeton LiveKit court, relais TURN).
- **Application** (`application/communication/echanges`) : `ConsulterLesEchanges`, `EchangerDansUnFil`,
  `GererLesGroupesDEchange`, `AppelerDansUnFil`; refus par défaut (`AccesAuxEchanges`) : permission
  `communication.echanges.participer` (intervenant, pilotage, inscription), `communication.echanges.animer`
  (pilotage) pour créer un groupe; une personne d'un partenaire n'entre qu'avec son portail
  (`partenaires.portail.utiliser`) et un rattachement actif à un partenaire actif, et ne connaît que ses groupes
  transverses. Un fil inconnu est **introuvable** (404). Dix actes journalisés (`CONSULTER_LES_ECHANGES` …
  `REPONDRE_A_UN_APPEL_DE_FIL`), précisés par le fil, le message ou l'appel, jamais par le texte.
- **Infrastructure** : `DepotEchangesJdbc`, `DepotAppelsDeFilJdbc`, `EchangesController` (`/api/echanges/**`, 22
  opérations); adaptateurs de composition `PartenairesPourLesEchanges` (répertoire, ADR-0047) et
  `PiecesDEchangeALEntrepot` (entrepôt des documents, chiffré par établissement, ADR-0061, ADR-0161); Liquibase
  **224** : douze tables commentées colonne par colonne, cloisonnées (RLS), dix en ajout seul
  (`echanges_en_ajout_seul`), effacées avec l'établissement à la fin du contrat, exportées avec lui.
- **Interface** : écran `/echanges` et `/echanges/:fil` (E16) — colonne des discussions par nature, recherche,
  non-lus écrits, appels entrants; fil (`role="log"`), réponses et réponses privées, « modifié », « supprimé par … »,
  réactions en mots (`aria-pressed`), pièces; rédaction; appel (voix ou vidéo) par la même salle média; gestion d'un
  groupe transverse dans le flux. Sous 1024 px, un volet à la fois. Lien depuis le portail partenaire.

### Écarts et précisions

1. **Appel à deux entre collègues** : `SessionAppel` est rattachée à un usager (elle se journalise au dossier); l'appel
   à deux entre intervenants est donc un `AppelDeFil` lancé depuis le fil à deux, avec les mêmes règles que l'appel
   de groupe et le même relais média. Rien ne change pour les appels avec l'usager.
2. **Temps réel** : les nouveaux messages et les appels entrants arrivent par relevé (15 s, en arrière-plan), non par
   la voie STOMP, qui s'abonne au fil d'un usager; annoncés poliment (`role="log"`, `role="status"`).
3. **Groupe d'équipe** : ses membres sont ceux de l'équipe active, à chaque lecture; ils lisent tout le fil (la
   continuité d'une équipe n'est pas datée). Le groupe s'ouvre à sa première lecture par un membre.
4. **Partenaire** : l'admission dans un groupe transverse est l'invitation explicite d'un modérateur (à un compte
   rattaché, partenaire actif); elle n'est pas, en plus, une fonction des règles du type (ADR-0141). Un partenaire ne
   modère pas, n'ouvre ni fil à deux ni annuaire.
5. **Pièces** : stockées sous le préfixe de l'établissement, dans un dossier réservé de l'entrepôt des documents;
   formats PDF, PNG, JPEG, texte; 10 Mio et 5 pièces par message. Le refus d'une pièce infectée est éprouvé par
   l'application (antivirus simulé) et, pour l'analyseur réel, par l'essai ClamAV des pièces jointes (même contrôle).
6. **Conservation réglable** : les échanges se conservent avec l'établissement; une catégorie de conservation propre
   (épuration par délai) n'est pas encore branchée — à décider avec le calendrier de conservation (ADR-0036).
