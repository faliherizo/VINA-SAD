# ADR-0109 — Veiller sur l'agenda entre deux plans, et relire les reçus de la passerelle mobile

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **6.7** (interventions impossibles à planifier, non assignées ou en chevauchement signalées
  aux responsables), **6.5** (l'intervenant touché par une réaffectation en est avisé)
- **Story** : US-461 (dépendance externe E-16)
- **S'appuie sur** : ADR-0095 (boîte d'envoi, relais, canaux), ADR-0072 (anomalies de planification), ADR-0049
  (verrou des tâches planifiées), ADR-0090 (sécurité au niveau des lignes)
- **Migration** : Liquibase 148

## Contexte et problème

L'ADR-0095 pousse les anomalies de planification au seul calcul d'un plan de routes. Entre deux plans, une
intervention à venir peut devenir non assignée — un intervenant retiré, une absence ajoutée, une compétence
retirée — ou entrer en chevauchement avec une autre du même intervenant : l'anomalie ne se voyait qu'en ouvrant
l'écran des routes (ADR-0072). Par ailleurs, la passerelle Expo qui **accepte** un message ne l'a pas encore
**remis** à l'appareil : elle rend un ticket dont le reçu (`getReceipts`) dit plus tard si APNs ou FCM l'ont pris,
ou si l'appareil n'existe plus. Ces reçus n'étaient pas relus : un appareil dont l'application a été désinstallée
après l'envoi gardait son jeton, et le journal des livraisons ne disait que l'acceptation.

## Options considérées

### Veille

1. **Traitement planifié par établissement, sous verrou ShedLock, horizon paramétré; anomalie identifiée par une
   empreinte entrée dans la clé d'idempotence de la boîte d'envoi** (retenue).
2. Pousser au moment de chaque geste qui crée l'anomalie (retrait d'un intervenant, absence, compétence, annulation)
   : écartée — une dizaine de cas d'utilisation de quatre modules (planification, horaires, compétences,
   continuité) à modifier, et une anomalie née d'une combinaison (deux assignations valides qui se chevauchent
   après un déplacement) n'appartient à aucun geste; la veille trouve tout ce que l'écran trouve, par la même règle
   (`AnomaliesDePlanification.detecter`).
3. Table « anomalies signalées » avec son état (ouverte, résolue) : écartée — elle double ce que la contrainte
   d'unicité de la boîte d'envoi garantit déjà, et un état de plus à tenir cohérent avec l'agenda.
4. Clé d'idempotence en clair (`occurrence:nature:intervenant:autre`) : écartée — elle dépasse 200 caractères avec
   le destinataire; l'empreinte (UUID nommé, déterministe) tient en 36.

### Reçus

1. **Ticket retenu avec la consignation de l'envoi accepté (même transaction), relu par un second traitement
   planifié après un quart d'heure; issue ajoutée au journal des livraisons, à la suite des tentatives** (retenue).
2. Relire le reçu dans la tentative d'envoi : écartée — la passerelle ne le prépare qu'après coup.
3. Journal des reçus séparé : écartée — le journal des livraisons est déjà le récit d'un envoi; un second journal
   obligerait à les fusionner pour répondre « l'avis a-t-il atteint l'appareil? ».
4. Considérer l'acceptation comme une remise : c'était l'état antérieur; il laisse les jetons morts en place et
   surestime ce que l'organisme peut affirmer.

## Décision

Options 1 et 1.

- **Domaine** : `AnomaliesDePlanification.Anomalie.empreinte()` — UUID nommé sur l'occurrence, la nature,
  l'intervenant et l'autre occurrence; `RecuAttendu` (ticket, jeton), porté par `ResultatDeLivraison.Livree`;
  `EnvoiDeNotification.Consignation` porte les `RecuARelire` d'une acceptation; `RecuARelire.relever` (quinze minutes
  avant la première relecture, « indisponible » après vingt-quatre heures, durée de conservation de la passerelle);
  `ReleveDuRecu` et ses issues `RECU_REMIS`, `RECU_REFUSE`, `RECU_APPAREIL_PERIME`, `RECU_INDISPONIBLE`. Ports :
  `RecusDeLivraison` (persistance), `PasserelleDesRecus` (relecture; rend vide si la passerelle n'a pas répondu).
- **Application** : `VeillerSurLaPlanification` — pour chaque établissement actif où le module « planification »
  est offert, sous le contexte système de l'établissement, chaque équipe active : occurrences de l'horizon
  (aujourd'hui à aujourd'hui + `veilleHorizonJours`, 7 par défaut, 1 à 31), anomalies à venir, moins les non
  assignées que le dernier plan de routes de leur jour a laissées (déjà signalées au calcul du plan); une émission
  `INTERVENTION_A_PLANIFIER` par anomalie, origine `veille:<empreinte>`, vers les membres de l'équipe qui détiennent
  `planification.interventions.planifier`. Texte fixé par le sujet, aucun renseignement de santé. `RelireLesRecus`
  — relit au plus 300 reçus dus, consigne chaque reçu prêt, retire le jeton d'un appareil inconnu.
- **Infrastructure** : `CanalExpoPush` rend un `RecuAttendu` par appareil accepté et implémente
  `PasserelleDesRecus` (`POST /--/api/v2/push/getReceipts`, `{"ids":[…]}`, mille tickets au plus, jeton d'accès
  facultatif). Table `recu_a_relire` (cloisonnée), écrite avec la consignation de l'envoi; la relecture ajoute une
  ligne au journal `livraison_de_notification` (rang suivant, ajout seul) et marque le reçu relu. Le simulateur
  Expo sert `getReceipts` au contrat public (tickets uniques, `DeviceNotRegistered` pour une application
  désinstallée, `InvalidCredentials`, reçus retenus).
- **Ordonnancement** : `OrdonnanceurDeLaVeilleDePlanification` (un battement toutes les
  5 min, `telesoin.ordonnanceur.veille-planification-cron`; fréquence par établissement, voir le complément) et `OrdonnanceurDesNotifications.relireLesRecus` (5 min,
  `telesoin.ordonnanceur.recus-ms`), hors cloisonnement (motif `ORDONNANCEUR`), sous ShedLock. Sans passerelle
  dans l'environnement, aucun envoi mobile n'est accepté et la relecture ne trouve rien.
- **Interfaces** : aucun écran ne change — la notification de la veille est celle de l'ADR-0095 (zone
  « Notifications », écran `/routes`); aucun point d'entrée d'API n'est ajouté.

## Conséquences

- Positives : une anomalie née hors plan atteint les responsables dans le quart d'heure, une seule fois, même avec
  plusieurs instances et plusieurs passages; une anomalie résolue n'est plus relevée; le journal des livraisons dit
  désormais si l'avis a été remis à l'appareil, et un appareil disparu cesse de recevoir. Preuves :
  `AnomaliesDePlanificationTest`, `RecusDeLivraisonTest`, `RoutesApplicationTest` › veille, `RelireLesRecusTest`,
  BDD US-461, `ContratDuCanalDeNotification` › reçus annoncés, `ContratDeLaPasserelleDesRecus` (Expo sur
  simulateur), `ContratDesRecusDeLivraison` (mémoire et PostgreSQL), `SimulateurExpoPushTest`,
  `VeilleDeLaPlanificationSurPostgresTest`, `NotificationsSurPostgresTest`.
- Négatives : une anomalie résolue puis revenue à l'identique (même occurrence, même nature) ne se repousse pas —
  l'écran des routes la montre toujours; la veille lit l'agenda de chaque équipe à chaque passage (coût linéaire en
  équipes × horizon, borné à 31 jours); les reçus ne sont éprouvés que sur le **simulateur** du contrat public
  d'Expo — sans projet EAS ni identifiants APNs/FCM de l'organisme, aucun reçu réel n'a été relu (E-16, E-21); un
  reçu toujours « pas prêt » en tête de file retarde les suivants jusqu'à vingt-quatre heures si le volume dépasse
  300 reçus par passage.

## Décisions à faire valider

1. ~~La fréquence de la veille (15 min) et l'horizon par défaut (7 jours)~~ — acceptés comme valeurs par défaut le
   2026-11-25, réglables par établissement.
2. Le même texte « Une intervention reste à planifier » pour la non-assignée et le chevauchement.
3. La durée de conservation des reçus relus (alignée sur le journal des livraisons, ADR-0095).

## Complément du 2026-11-25 — fréquence par établissement

Le paramètre `veilleFrequenceMinutes` (module « planification ») vaut 5, 10, 15 (défaut), 30 ou 60. Le traitement bat
toutes les cinq minutes, aligné sur l'horloge; un établissement n'est veillé qu'aux battements qui tombent sur un multiple
de sa fréquence (`FrequenceDeLaVeille`). Aucun état à conserver entre instances. Conséquences : un battement manqué
(instance arrêtée, passage précédent encore sous verrou) reporte la veille au multiple suivant; `veille-planification-ms`
et `veille-planification-delai-ms` n'existent plus, remplacés par `veille-planification-cron`. Option écartée : mémoriser
le dernier passage par établissement — un état de plus pour un gain nul, la veille étant idempotente.
