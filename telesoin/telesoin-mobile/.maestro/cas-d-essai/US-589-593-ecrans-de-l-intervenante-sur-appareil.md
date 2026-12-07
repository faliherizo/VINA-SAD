# Cas d'essai — les écrans de l'intervenante sur l'appareil (US-589 à US-593)

- **Exigences** : Devis 3.5, 7.1 (visite), 6.5, 10.1 (messages de l'équipe), 6.8, 6.9, 16.11 (envois et hors ligne),
  4.2; décision ADR-0193; maquettes M01 à M10 (`docs/XX977349-261102/analyse/04_maquettes/refonte-sad-mobile/`).
- **Parcours** : `.maestro/10-ecrans-de-l-intervenante.yaml`, joué par `outils/demontrer-sur-appareils.sh` après le
  parcours 08. Le script ouvre d'abord à la doublure les cinq onglets de l'équipe (`POST /__controle/navigation`,
  `equipe.onglets` de `.maestro/donnees/demonstration.json`), contrôle ensuite qu'une seule réponse est arrivée dans le
  fil à deux (IN-04), consigne la hiérarchie de « Ma journée », puis rend la navigation par défaut.
- **Données** : `.maestro/donnees/demonstration.json`, section `equipe` (deux tâches, dont une en retard; deux
  discussions; le fil `f-a-deux` et la réponse attendue).
- **Appareils** : émulateur Android du script; simulateur iOS quand la passe iOS se construit.
- **Non éprouvé ici** : la vraie API (navigation par permissions, portée, journal) — voir la passe contre la
  démonstration OVH.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| IN-01 | Intervenante connectée, cinq onglets ouverts | Se connecter | « Ma journée » s'ouvre d'abord; « Tâches : 2 … » est un bouton nommé; « État des envois : tout est envoyé » |
| IN-02 | Tournée téléchargée | « Ma tournée », ouvrir la fiche de Tremblay, Louise; « Je suis sur place »; « Retour à ma tournée » | « Visite — Tremblay, Louise » en écran poussé; « Sur place depuis … » écrit; le retour ramène à la tournée |
| IN-03 | Deux tâches, l'une échue | « Mes tâches » | « Rappeler la pharmacie » paraît, « En retard » écrit (pas seulement par la couleur) |
| IN-04 | Discussion à deux avec Gagnon, Rita, deux messages non lus | Ouvrir « Gagnon, Rita, 2 non lus »; écrire dans « Votre réponse »; « Envoyer » | Le message de l'équipe se lit; la doublure reçoit **une seule** réponse, « Je serai chez Mme Tremblay… » |
| IN-05 | En ligne, rien en attente | Toucher le témoin « État des envois : tout est envoyé »; « Retour » | « Envois et hors ligne » s'ouvre et dit l'état en ligne; « Retour » le referme |
