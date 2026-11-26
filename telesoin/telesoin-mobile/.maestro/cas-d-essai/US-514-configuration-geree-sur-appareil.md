# Cas d'essai — US-514 : configuration gérée et effacement sélectif sur simulateur iOS et émulateur Android

- **Exigences** : Devis 16.11, 23.8, 23.9 (ADR-0129, ADR-0132).
- **Parcours** : `.maestro/05-configuration-geree.yaml`, `.maestro/06-effacement-selectif.yaml`.
- **Injection** (script, à la place d'une console MDM) : iOS —
  `xcrun simctl spawn <appareil> defaults write ca.vinaitsolution.telesoin com.apple.configuration.managed -dict …`,
  la clé même où AppConfig dépose les valeurs; Android — le fichier des restrictions d'application
  (`/data/system/users/0/res_ca.vinaitsolution.telesoin.xml`, celui qu'écrit `DevicePolicyManager`), écrit en
  `adb root` sur l'image `google_apis`, lu par `RestrictionsManager` dans le module natif `ConfigurationGeree`.
- **Non éprouvé** : une vraie console MDM (Intune, Workspace ONE…) et un appareil inscrit (question 23.8).

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| MG-01 | `racineApi` = `https://telesoin.exemple.ca` | Ouvrir l'application | « Serveur réglé par votre organisation : https://telesoin.exemple.ca »; plus de champ d'adresse |
| MG-02 | `racineApi` = `http://…` (en clair) | Ouvrir l'application | « Réglage de votre organisation écarté — racineApi : … »; le champ d'adresse demeure |
| MG-03 | Session ouverte, tournée et note en file sur l'appareil | Pousser `ordreDEffacement`, revenir à l'application | Écran de connexion : « Votre organisation a effacé de cet appareil la tournée, les saisies en attente et la session. » |
| MG-04 | Après MG-03 | Lire le stockage de l'application et le trousseau | Plus de coffre de tournée ni de clé; l'application reste installée |
| MG-05 | Même ordre toujours présent | Rouvrir l'application, se reconnecter | Rien n'est effacé une seconde fois : la nouvelle session vit |
