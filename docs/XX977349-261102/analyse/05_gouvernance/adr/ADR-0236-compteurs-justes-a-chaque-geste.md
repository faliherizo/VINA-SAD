# ADR-0236 — Compteurs justes à chaque geste : tâches « à voir » par personne, lecture des messages sur le téléphone, signal entre onglets

- **Statut** : Accepté
- **Date** : 2026-12-11
- **Story** : US-632 (demande du 2026-12-11 : « le total doit incrémenter / décrémenter quand on ouvre la tâche, pareil
  pour les messages »)
- **S'appuie sur** : ADR-0229 (accès ordinaires par Spring Data JPA), US-610 (D2 : tâches d'équipe comptées; D4 : son
  propre message n'est jamais compté), US-568 et US-580 (accès « Tâches » et « Messages » de la barre)
- **Migrations** : Liquibase 370 (PostgreSQL, cloisonnée par `telesoin_cloisonner`) et 371 (SQL Server, politique de
  sécurité posée par `270-cloisonnement-en-dernier`)

## Contexte et problème

L'inventaire des compteurs (cas `telesoin-ui/e2e/scenarios/compteurs-des-notifications.cas.md`) a montré que :

1. la pastille « Tâches » du poste comptait les tâches **ouvertes** : ouvrir une tâche ne la faisait pas tomber, car
   rien ne distinguait une tâche vue d'une tâche jamais ouverte;
2. cette pastille n'était lue qu'à la connexion : une tâche confiée par une autre personne n'y montait qu'au
   rechargement;
3. une lecture faite dans un onglet laissait les autres onglets de la même personne faux jusqu'au relevé suivant;
4. sur le téléphone, l'usager et le proche devaient toucher « Marquer comme lu » message par message, et l'onglet
   attendait le relevé de trente secondes; surtout, le drapeau « lu » du serveur est **unique par message** : le proche
   qui ouvrait « Messages » aurait marqué lus, pour l'équipe, les messages que l'usager lui adressait.

## Options considérées

1. **Faire tomber la pastille des tâches en la recomptant côté client.** Rejetée : le compte serait faux sur un autre
   onglet, un autre appareil, et pour toute tâche hors de la page chargée.
2. **Un drapeau « vue » porté par la tâche.** Rejetée : une tâche d'équipe est vue par plusieurs personnes; la
   première ouverture l'effacerait pour toutes (même défaut que le drapeau « lu » des messages).
3. **Une consultation par personne, persistée (retenue).** Table `consultation_de_tache` (tâche, personne,
   établissement, première consultation), cloisonnée par établissement. Une tâche est « à voir » pour une personne si
   elle est ouverte (À faire, En cours), dans sa portée de lecture, et **jamais consultée par elle**. Sont des
   consultations : l'ouverture explicite (`POST /api/taches/{id}/consultation`, appelée à l'ouverture de l'historique
   sur le poste et de la carte sur le téléphone), la création à la main (l'auteure ne voit pas sa propre tâche « à
   voir »; une tâche née d'une alerte reste à voir pour tous), une transition et une réassignation (agir vaut avoir
   vu). Le compte `aVoir` s'ajoute à `GET /api/taches/compteurs`; la file porte `aVoir` par ligne.
4. **Pousser chaque compteur par WebSocket.** Écartée pour cette story : les sujets STOMP existants sont par usager
   (`/topic/usagers/{id}/…`), non par personne connectée; ouvrir un canal par personne est un chantier distinct. Le
   compte monte au relevé (60 s sur le poste, 30 s sur le téléphone, en arrière-plan) et tombe **aussitôt** par le
   geste.

Pour la synchronisation entre onglets : un service racine `SignalDesCompteurs` publie « relire » sur un
`BroadcastChannel` après toute lecture ou geste qui change un compte, et relance aussi au retour sur un onglet masqué
(`visibilitychange`, pour une lecture faite sur un autre appareil). Les relevés des tâches, de la messagerie et des
échanges relisent leur compte à ce signal.

Pour les messages du téléphone : l'usager et le proche ne comptent « à lire » que les messages de l'équipe
(`roleAuteur = INTERVENANT`), et ceux-ci sont lus d'eux-mêmes quand l'écran « Messages » les affiche; l'onglet relit
son compte aussitôt. Un message de l'usager ou du proche, adressé à l'équipe, n'est jamais marqué lu depuis le
téléphone : il reste à lire pour l'équipe.

## Conséquences

- La pastille « Tâches » et son annonce (`role="status"`, WCAG 4.1.3) disent « n tâches à voir ». L'écran des tâches
  gagne la tuile « À voir » et la mention « À voir — jamais ouverte »; « Ma journée » du téléphone dit « n à voir ».
- `GererLesTaches.consulter` est journalisé comme une consultation (`CONSULTER_LES_TACHES`), mêmes habilitations et
  même portée que l'historique : une adresse saisie à la main ne fait pas « voir » une tâche hors de la portée.
- Coût : une ligne par (tâche, personne) au plus; supprimée avec la tâche (`on delete cascade`). Une seule requête
  `consulteesParmi` par page de file.
- Ce qui reste : un canal temps réel par personne (option 4) rendrait la montée immédiate; l'icône de l'application
  mobile ne porte pas de pastille (`shouldSetBadge: false`), et le titre de la page web ne porte pas de compte — ni
  l'un ni l'autre n'existait avant cette story.
