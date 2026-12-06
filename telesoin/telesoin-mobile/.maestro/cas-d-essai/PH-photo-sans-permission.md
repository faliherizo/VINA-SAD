# Cas d'essai — choix de la photo de profil sans permission (reste-à-faire § 4.1)

- **Exigences** : Devis 23.11 (composants installés sur les postes); politique de Google Play sur les autorisations
  photo et vidéo (un choix ponctuel passe par le sélecteur du système, sans `READ_MEDIA_IMAGES`).
- **Parcours** : `.maestro/08-photo-sans-permission.yaml`, joué par `outils/demontrer-sur-appareils.sh` après la
  reconnexion de l'intervenant; essai de source : `src/local/essais/permissions.test.ts`.
- **Appareils** : émulateur Android du script; simulateur iOS (PHPicker) quand la passe iOS se construit (Xcode 26).
- **Éprouvé le 2026-12-05** : émulateur Android 14 (API 34), connecté à la démonstration OVH
  (`https://telesoin.vinaitsolution.com`, compte `inf.tremblay`) : le sélecteur du système s'ouvre (« This app can
  only access the photos you select »), sans boîte de permission; PH-01 et PH-02 réussis.
- **Non éprouvé** : Android 12 et moins sur appareil réel (sélecteur repris par les services Google Play); dépôt
  effectif d'une photo, que la doublure de l'API ne sert pas.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| PH-01 | Intervenant connecté, onglet « Compte » | Toucher « Ajouter ma photo » | Le sélecteur du système couvre l'application; **aucune** boîte de permission (« Autoriser », « Allow ») |
| PH-02 | Sélecteur ouvert | Revenir sans choisir | « Mon compte » revient, sans message de refus d'accès aux photos |
