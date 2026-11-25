# Cas d'essai — US-461 : veiller sur l'agenda entre deux plans, et relire les reçus de la passerelle mobile

- **Exigences** : Devis 6.7 — les interventions demeurées non assignées ou en chevauchement sont **signalées aux
  responsables**, même hors du calcul d'un plan de routes; Devis 6.5 — l'intervenant touché par une réaffectation
  en est avisé, et la plateforme sait si l'avis a bien atteint son appareil.
- **Objets essayés** : `VeillerSurLaPlanification` (application, planification), `RelireLesRecus` (application,
  notification); `AnomaliesDePlanification.Anomalie.empreinte`, `RecuARelire`, `ReleveDuRecu` (domaine) — ADR-0109,
  Liquibase 148.
- **Fonctionnalité** : `src/bdd/resources/bdd/application/notification/veille-et-recus-de-livraison.feature`.
- **Doubles** : la boîte d'envoi et les reçus en mémoire (`NotificationsEnMemoire.Boite`), qui tiennent le contrat
  de PostgreSQL (`ContratDeLaBoiteDEnvoi`, `ContratDesRecusDeLivraison`); la passerelle des reçus scénarisée, dont
  le contrat est rejoué contre le simulateur Expo (`RecusExpoPushTest`).
- **Autres preuves** : `AnomaliesDePlanificationTest` › empreinte; `RecusDeLivraisonTest`; `RoutesApplicationTest` ›
  veille; `RelireLesRecusTest`; `ContratDuCanalDeNotification` › reçus annoncés; `SimulateurExpoPushTest` › reçus;
  `VeilleDeLaPlanificationSurPostgresTest`; `NotificationsSurPostgresTest` › reçus.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | Équipe SAD : « inf.b » planifie, « inf.a » intervient; une visite demain sans intervenant | La veille passe | « inf.b » reçoit « Une intervention reste à planifier » dans l'application; « inf.a » rien | 6.7 : signalée aux responsables, texte du sujet |
| CE-02 | CE-01 | La veille passe une seconde fois | Toujours une seule notification | Une seule fois par anomalie (idempotence de la boîte d'envoi) |
| CE-03 | Deux visites de demain, même heure, toutes deux à « inf.a » | La veille passe | Une notification pour le chevauchement | 6.7 : chevauchement impossible signalé |
| CE-04 | CE-01, puis la visite est confiée à « inf.a » | La veille passe | Aucune notification de plus | L'anomalie résolue ne repousse rien |
| CE-05 | Une visite sans intervenant dans dix jours; horizon de sept jours | La veille passe | Aucune notification | Horizon paramétré par l'établissement |
| CE-11 | Une visite demain sans intervenant; l'établissement veille toutes les heures | Un battement à 10 h 15, puis à 11 h | Rien à 10 h 15; la notification à 11 h | La fréquence de la veille est un paramètre de l'établissement |
| CE-06 | Une visite de demain que le dernier plan de routes n'a pas pu placer | La veille passe | Aucune notification | Déjà signalée au calcul du plan (ADR-0095) |
| CE-07 | Un envoi mobile accepté par la passerelle, il y a vingt minutes | La passerelle dit le reçu « remis » | Journal : « RECU_REMIS »; le jeton reste | 6.5 : remise à l'appareil consignée |
| CE-08 | CE-07, mais l'application a été désinstallée | La passerelle dit « DeviceNotRegistered » | Journal : « RECU_APPAREIL_PERIME »; le jeton est retiré | Un appareil disparu ne reçoit plus rien |
| CE-09 | Un envoi accepté dont la passerelle ne rend pas le reçu | Relire après une heure, puis après un jour | D'abord rien; ensuite « RECU_INDISPONIBLE » | Pas de relecture sans fin |
| CE-10 | Un envoi accepté, passerelle injoignable | Relire | Rien n'est consigné; le reçu reste à relire | Reprise au passage suivant |
