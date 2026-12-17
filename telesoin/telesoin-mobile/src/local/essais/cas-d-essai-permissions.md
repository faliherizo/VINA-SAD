# Cas d'essai — permissions de l'application mobile

- **Exigence** : Devis 23.11 (composants installés sur les postes); règles des magasins : Google Play refuse une
  permission déclarée sans usage, et réserve `READ_MEDIA_IMAGES` aux applications qui accèdent aux photos en continu
  (politique des autorisations photo et vidéo); Apple refuse une clé d'usage sans code qui la justifie.
- **Objets essayés** : `app.json` (`android.permissions`, `android.blockedPermissions`), `src/ecrans/MonCompte.tsx`
  (choix de la photo de profil) — `reste-a-faire.md` § 4.1.
- **Essai** : `permissions.test.ts` (Node, `npm test`).
- **Hors de portée de cet essai** : le manifeste fusionné d'une construction réelle (`expo prebuild` puis
  `aapt dump permissions`), relu à chaque APK d'essai; le choix d'une photo sur un appareil Android 12 et 16.

Le sélecteur de photos du système (Android 13 et plus, et sa reprise par les services Google Play en dessous;
PHPicker sur iOS 14 et plus) remet la seule photo choisie sans qu'aucune permission ne soit accordée. Demander
l'accès à la photothèque avant de l'ouvrir déclarerait des permissions inutiles : `READ_`/`WRITE_EXTERNAL_STORAGE`
jusqu'à Android 12, `READ_MEDIA_IMAGES` au-delà.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | `app.json` | Lire les permissions Android déclarées | Localisation pendant l'utilisation (`ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION`), et depuis US-634 la caméra, le micro et le réglage audio de l'appel (`CAMERA`, `RECORD_AUDIO`, `MODIFY_AUDIO_SETTINGS`) | Rien de déclaré sans code qui s'en sert |
| CE-02 | `app.json` | Lire les permissions bloquées | Arrière-plan, superposition (`SYSTEM_ALERT_WINDOW`), stockage ancien et photothèque (`READ_`/`WRITE_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `READ_MEDIA_VIDEO`, `READ_MEDIA_VISUAL_USER_SELECTED`) bloqués | Une dépendance ou le gabarit de `prebuild` ne les réintroduit pas |
| CE-03 | `app.json` | Croiser déclarées et bloquées | Aucune permission à la fois déclarée et bloquée | Configuration non contradictoire |
| CE-04 | `MonCompte.tsx` | Chercher une demande d'accès à la photothèque | Aucun appel à `requestMediaLibraryPermissionsAsync`; `launchImageLibraryAsync` ouvre le sélecteur | Le choix d'une photo n'exige aucune permission |
| CE-05 | `app.json`, `SalleDAppel.tsx` (US-634) | Lire les textes d'usage iOS et l'ordre explication → demande | La caméra dit le repli audio, le micro dit pourquoi; l'explication à l'écran précède la demande du système | Permissions expliquées avant la demande |
| CE-06 | `app.json` | Lire `allowBackup` | `false` : ni la session, ni la tournée, ni les mesures en attente ne partent dans la sauvegarde Android du téléphone; `outils/construire-apk.sh` le revérifie dans l'APK construit | 16.11, 23.9 : données locales protégées |
