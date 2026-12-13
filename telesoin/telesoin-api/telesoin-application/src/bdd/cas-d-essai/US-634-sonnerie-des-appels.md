# Cas d'essai — US-634 : sonnerie des appels sur le téléphone de l'usager (application)

- **Exigence** : appel vidéo natif de l'usager sur téléphone — rien ne sonnait quand l'application était fermée
  (constat d'US-633); sonnerie par notification poussée (APNs VoIP, FCM haute priorité) **sans contenu clinique**
  (ADR-0251).
- **Objets essayés** : `EnregistrerUnAppareilDeSonnerie`, `FaireSonnerLesAppareils`, `RegleDeSonnerie`,
  `SignalDeSonnerie`, sur le dépôt `AppareilsDeSonnerieEnMemoire` et ses passerelles enregistreuses (une par voie).
- **Fonctionnalité** : `src/bdd/resources/bdd/application/communication/sonnerie-des-appels.feature`.
- **Principe** : le téléphone s'inscrit au dossier sous le titre de rejoindre un appel, côté domicile seulement; un
  appel ouvert fait sonner les téléphones du dossier sauf celui de l'appelant, un proche seulement si son consentement
  est actif à l'instant; tout autre état fait taire; la charge utile ne nomme que l'appel, le geste, la vidéo et
  l'échéance; un jeton que la voie dit périmé est retiré.
- **Bout en bout** : voie HTTP (`SonnerieDesAppelsHttpTest`, bac à sable du profil de développement); dépôt sur
  PostgreSQL et SQL Server (`AppareilsDeSonnerieJpaSurPostgresTest`, `AppareilsDeSonnerieJpaSurSqlServerTest`);
  passerelles réelles face à leur simulateur (`PasserelleFcmTest`, `PasserelleApnsVoipTest`); application mobile par
  Maestro (flux 13 et 14).

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | L'usagère a inscrit son iPhone (APNs VoIP) | L'infirmière ouvre un appel vidéo | Une poussée « SONNER » par APNs VoIP, échéance à deux minutes, charge sans nom ni nature ni dossier | Sonner un appel ouvert; aucun contenu clinique |
| CE-02 | CE-01 | L'usagère répond (appel en cours) | Une poussée « TAIRE » | Tout état autre qu'ouvert fait taire |
| CE-03 | L'usagère a inscrit son téléphone | L'usagère appelle elle-même son équipe | Aucune poussée | L'appelant ne sonne jamais |
| CE-04 | Le proche a inscrit son téléphone Android, consentement actif | L'infirmière appelle; puis le consentement est révoqué et elle rappelle | Une poussée FCM au premier appel, aucune au second | Consentement relu à chaque sonnerie |
| CE-05 | Le téléphone de l'usagère a été désinstallé (jeton périmé) | L'infirmière appelle | Aucune remise; le jeton est retiré du dossier | Un jeton périmé se retire |
| CE-06 | Aucune | L'infirmière tente d'inscrire son propre téléphone au dossier | Accès refusé | Réservé au côté du domicile |
| CE-07 | Aucune | Un proche sans consentement tente d'inscrire son téléphone | Accès refusé | Titre de rejoindre un appel exigé |
