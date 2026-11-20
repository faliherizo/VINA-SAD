# Cas d'essai — US-424 : répertoire des partenaires, mandat et avis du portail (domaine)

- **Exigences** : Devis 8.1 — « maintient un répertoire des partenaires avec leurs coordonnées, territoires,
  services, capacités, responsables et statuts »; 8.3 — « séparation stricte des données accessibles à chaque
  partenaire […] minimum nécessaire »; 8.4 — « échanges bidirectionnels »; 8.5 — « signaler les écarts ou
  événements nécessitant un suivi »; 8.6 — « notifie les partenaires des nouvelles demandes, modifications,
  échéances et actions requises ».
- **Objets essayés** : `FicheDuPartenaire`, `Partenaire.modifier`, `EntenteDePartenariat.couvre`, `Mandat`,
  `Signalement.prendreEnCharge`, `FilDesAvis`, `MandatsDesPartenaires.MandatConfie.couvre` (ADR-0047).
- **Fonctionnalité** : `src/bdd/resources/bdd/domaine/partenaire/partenaires-mandats-et-avis.feature`.

| Cas | Situation de départ | Geste | Résultat attendu | Règle vérifiée |
|---|---|---|---|---|
| CE-01 | — | Décrire un partenaire : nom, type, téléphone, territoire, service, responsable | Fiche acceptée, active | 8.1 : ce que le répertoire tient |
| CE-02 | — | Décrire un partenaire suspendu sans motif | Refus « dit pourquoi » | Une suspension est motivée |
| CE-03 | Un partenaire inscrit | Le modifier sans rien changer | Refus « Rien n'a changé » | Une version trace un changement |
| CE-04 | Un partenaire inscrit | Le suspendre, motif à l'appui | Version 2, partenaire inactif | Versions en ajout seul |
| CE-05 | Une entente du 1er janvier au 31 décembre 2027 sur l'aide à domicile | Demander si elle couvre l'aide à domicile le 31 décembre, puis le 1er janvier 2028 | Oui, puis non | Période d'une entente, bornes comprises |
| CE-06 | Un mandat terminé | Exiger qu'il soit en cours pour y écrire | Refus « a pris fin » | Plus d'échange sur un mandat terminé |
| CE-07 | Un signalement pris en charge | Le prendre en charge de nouveau | Refus « déjà pris en charge » | Une seule prise en charge |
| CE-08 | Un mandat terminé il y a une heure et une demande en attente depuis 90 jours | Composer les avis | La demande d'abord, puis la fin du mandat | Les actions requises passent avant; une demande en attente l'est quel que soit son âge |
| CE-09 | Un mandat confié le 1er février sur une demande | Demander s'il couvre une occurrence de cette demande le 2 février, puis le 31 janvier, puis une occurrence d'une autre demande | Oui, non, non | Le partenaire ne confirme que ce que son mandat couvre (8.3, 8.5) |
