# Cas e2e — vidéoconférence sur un vrai serveur et son serveur média (US-633)

- **Spécification** : `e2e/ovh/appel-video-ovh.spec.ts` (projet `ovh`, filmé : l'infirmière par la vidéo du projet,
  l'usagère par celle de son second contexte). Les cas se suivent (mode `serial`).
- **Données** : `e2e/ovh/donnees/appel-video-ovh.json`.
- **Comptes** : `inf.tremblay` appelle, `louise.tremblay` reçoit dans son espace web (`/mon-espace/<dossier>`). Une
  connexion par compte et par exécution (sessions reprises), loin du frein de dix tentatives par quinze minutes.
- **Média** : caméra et micro simulés par Chrome (`--use-fake-device-for-media-stream`). Tout le reste est réel :
  signalisation, jetons d'accès, serveur média et relais de la démonstration.
- **Preuve du média** : chacune reçoit une piste de l'autre (un élément `video` ou `audio` rattaché à la scène). « Appel
  en cours » ne suffit pas : il s'affiche dès la signalisation, avant le moindre paquet.
- **Normes** : à chaque état et à 360, 390, 768, 1280 et 1680 px : axe-core sans violation, aucun débordement, aucun
  recouvrement, aucun texte recouvert, cibles ≥ 24 px (SGQRI 008 3.0 / WCAG 2.2 AA).
- **Le téléphone** : le même appel, reçu dans l'application installée, est éprouvé par
  `telesoin-mobile/.maestro/ovh/26-usagere-appel-video.yaml` (OM-U-09), sur iPhone puis sur Android.

## Lancement

```bash
cd telesoin/telesoin-ui
# Sur la démonstration OVH (défaut) :
E2E_OVH=1 npx playwright test --project=ovh appel-video-ovh --output e2e/resultats/ovh-appel-$(date +%Y%m%d%H%M)
# Sur la pile locale de tournage :
OVH_BASE=http://localhost:14400 E2E_OVH=1 npx playwright test --project=ovh appel-video-ovh
```

## Cas

| Cas | Étapes | Attendu |
|---|---|---|
| OVH-APPEL-1 | L'infirmière, dossier de Louise, « Notes et formulaires » : nature « Suivi programmé », « Appel vidéo » | La salle s'ouvre chez elle; l'espace de Louise sonne « Appel vidéo de votre équipe de soins » en quelques secondes; contrôles sur la sonnerie |
| OVH-APPEL-1 | Louise : « Répondre » | Salle ouverte des deux côtés; l'état passe « En cours » chez l'infirmière; **chacune reçoit la piste de l'autre**; contrôles des deux côtés |
| OVH-APPEL-1 | Louise : « Raccrocher » | « L'appel est terminé. » chez l'infirmière, sa salle se ferme; au serveur : appel vidéo, `TERMINE`, avec ses participants |
| OVH-APPEL-2 | « Appel audio »; Louise : « Pas maintenant »; puis l'infirmière raccroche | La sonnerie dit « Appel audio de votre équipe de soins », jamais « vidéo »; écartée, elle ne revient pas au relevé suivant (le web n'envoie aucun refus au serveur); l'infirmière sonne toujours, raccroche; au serveur : audio, `ANNULE` |
| OVH-APPEL-3 | « Appel vidéo »; l'infirmière raccroche pendant la sonnerie | L'espace de Louise cesse aussitôt de sonner; au serveur : `ANNULE` |
