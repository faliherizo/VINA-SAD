# ADR-0193 — Refonte SAD de l'application mobile : la journée de l'intervenante, la visite en écran poussé, l'accueil de l'usager

- **Statut** : Accepté (2026-12-07); réalisation par stories US-589 à US-594.
- **Date** : 2026-12-07
- **Exigences** : Devis **3.5**, **4.8**, **5.6**, **5.7**, **5.8**, **6.4**, **6.5**, **6.8**, **6.9**, **7.1** à
  **7.3**, **10.1**, **16.18**
- **S'appuie sur** : ADR-0149 (maquettes mobiles par profil, six onglets au plus), ADR-0085 (orientation),
  ADR-0078 (coffre natif), ADR-0104 (carte de la tournée), ADR-0103 (position relevée une fois)
- **Maquette** : [`04_maquettes/refonte-sad-mobile/`](../../04_maquettes/refonte-sad-mobile/00_refonte_sad_mobile.md)
  (M01 à M16, traçabilité dans `03_validation.md`)

## Contexte et problème

L'application mobile a été construite pour la personne suivie. L'intervenante n'y a que deux onglets, « Tournée » et
« Compte ». Ses tâches (5.6, 5.7), les documents à signer (4.8), les messages de l'équipe (10.1) et les changements
de dernière minute (6.5) sont sur le web, qu'elle n'ouvre pas entre deux domiciles. Les points d'entrée existent tous
(`/api/taches`, `/api/signatures/a-traiter`, `/api/echanges`) et ne sont appelés par aucun écran mobile.

La visite, cœur du travail terrain, est une fiche dépliée dans la liste de la tournée. La personne suivie, elle, voit
ses mesures et ses messages, jamais sa prochaine visite (5.8) : aucun point d'entrée ne la lui donne.

## Facteurs de décision

- Une intervenante qui travaille debout, parfois gantée, entre deux domiciles, souvent hors réseau.
- Une personne âgée : six onglets au plus, un niveau d'imbrication (ADR-0149), cibles de 56 points.
- Les onglets restent décidés par le serveur (modules, permissions, US-105) : l'application organise, le serveur offre.
- Tout ce qui est configurable au serveur le reste : cycle de vie des tâches, motifs, gabarits, règles de signature.
- Aucune nouvelle dépendance native sans besoin démontré.
- Le hors-ligne de la tournée (chiffrement, coffre, synchronisation) ne change pas.

## Options considérées

1. **Organisation par profil, cinq onglets pour l'intervenante, visite en écran poussé** (maquette M01 à M16).
2. **Ajouter des onglets à l'intervenante sans écran de journée** : Tournée, Tâches, Signatures, Messages, Compte. Pas
   de vue d'ensemble; les changements de dernière minute restent sans place.
3. **Renvoyer l'intervenante au web responsive** pour tâches, signatures et messages. Deux applications sur le terrain,
   et la session web n'a ni hors-ligne ni coffre.
4. **Bibliothèque de navigation** (`@react-navigation`) pour la pile de la visite. Apporte une pile, des transitions et
   des dépendances natives pour un seul niveau poussé.

## Décision

Option 1.

**Intervenante — cinq onglets** : Journée (M01), Tournée (M02, M03), Tâches (M08), Messages (M09), Compte.

- **Journée** est l'écran d'ouverture. Elle assemble, côté application, des points d'entrée existants (tournée,
  compteurs de tâches, signatures à traiter, échanges). Une carte qui ne se lit pas le dit sans masquer les autres.
- **Visite** (M04) et ses sous-écrans (Documenter M05, Confirmer M06) s'empilent sur l'onglet, avec un retour nommé.
  La pile est un état local de l'onglet (un niveau, au plus deux), sans bibliothèque de navigation : la règle écrite
  dans `BarreDOnglets` (« le jour où un écran devra s'empiler sur un autre ») est appliquée a minima.
- **Signatures** (M07) s'ouvrent depuis la journée, sans onglet propre.
- **Tâches** : les transitions offertes sont **celles que le serveur rend** pour chaque tâche (`transitions[]` : code,
  libellé, `motifExige`, `realisationExigee`). L'application n'en code aucune. Un motif ou une note de réalisation
  exigés sont demandés avant l'envoi, puis le serveur tranche.
- **Témoin des envois** (M10) en tête de chaque écran de l'intervenante.

**Usager et proche aidant — six onglets** : Accueil (M11) remplace l'onglet d'ouverture; Documents (M15) réunit
fiches, questionnaires et plans remis, ce qui libère la place de l'accueil sans dépasser six.

**Point d'entrée ajouté** : `GET /api/espace-usager/{id}/prochaines-visites`. Il rend jour, heure approximative,
profession et prénom de l'intervenante, service et durée prévue, **sans** adresse ni nom de famille de
l'intervenante. Il est autorisé à l'usager pour lui-même et au proche selon son consentement (16.18). Le port de
lecture de la planification renvoie un DTO, et l'espace usager n'accède pas aux tables de la planification.

**Logique hors des écrans** : groupement des tâches (en retard, aujourd'hui, plus tard), validation d'une transition,
différence de deux paquets de tournée (changements depuis ce matin) et assemblage de la journée sont des fonctions
pures sous `src/intervenant`. Elles relèvent de la porte de 96 % par fichier de `npm test`.

## Conséquences

- Positives : l'intervenante a sa journée, ses tâches, ses signatures et ses messages sur le téléphone; chaque écran
  sert des exigences nommées; aucune règle métier n'est dupliquée (cycle de vie et règles lus au serveur).
- Négatives : l'écran d'ouverture appelle quatre points d'entrée au lieu d'un; chacun est borné (compteurs, première
  page) et la journée se lit depuis le paquet chiffré quand le réseau manque. La pile maison devra être revue si un
  troisième niveau apparaît.
- Essais : unitaires (`npm test`), rendu web `e2e:mobile-natif` (axe-core dans chaque état, aucune superposition,
  portrait et paysage), Maestro sur émulateur; côté API, contrat et autorisation du nouveau point d'entrée.

## Stories

| Story | Portée |
|---|---|
| US-589 | Tâches de l'intervenante (M08) : file à soi, transitions du serveur, motif et réalisation exigés, ajout ponctuel |
| US-590 | Journée de l'intervenante (M01) : prochaine visite, compteurs, changements depuis ce matin |
| US-591 | Signatures à traiter sur le téléphone (M07) |
| US-592 | Messages de l'équipe (M09) |
| US-593 | Visite en écran poussé (M04 à M06) et témoin des envois (M10) |
| US-594 | Prochaines visites de l'usager : point d'entrée et accueil (M11), documents réunis (M15) |
