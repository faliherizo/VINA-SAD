# Cas e2e — Choisir une personne existante dès trois caractères : proche aidant et ouverture d'un compte

- **Exigence** : demande du 2026-12-08 (« quand on renseigne les informations de l'utilisateur, ajoute
  l'autocomplétion après 3 caractères », « comment ajouter une personne aidante pour un patient »); Devis 3.2 (fiche
  synthèse, personnes-ressources); US-603; ADR-0206, qui prolonge ADR-0203.
- **Écrans** :
  - `/usagers/:id/fiche`, formulaire « Modifier la fiche », champ « Nom » d'une personne-ressource; compte
    « intervenant »;
  - `/administration`, carte « Ouvrir un compte », champ « Nom affiché »; compte « administration ».
- **Données** : `e2e/donnees/suggestions-de-personnes.json`. La réponse de
  `GET /api/registre-usagers/proches-connus?saisie=pau` est simulée; les comptes de l'établissement sont ceux du jeu
  commun (`inf.tremblay` « Tremblay, Julie », `magasin.capitale` fermé). Côté serveur, le tri, le seuil de trois
  lettres, l'exclusion de l'intervenante et de l'usager et le refus du proche (403) sont éprouvés par
  `ProchesConnusTest`, le scénario BDD `proches-connus.feature` et `ParcoursHttpCompletTest`.
- **Contrôles à chaque état** : axe-core sans violation, liste ouverte comprise; aux largeurs de référence, aucun
  débordement, aucun recouvrement; cibles d'au moins 44 px sur la fiche, 24 px (minimum AA) sur l'administration des
  comptes, écran du personnel administratif. La liste s'insère dans le flux et ne recouvre rien.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CS-1 | fiche en modification, personne-ressource ajoutée | taper « pa » dans « Nom » | aucune requête; l'état dit qu'il faut au moins 3 caractères |
| CS-2 | idem | taper « pau » | une requête `saisie=pau`; deux options « Paul Boucher », distinguées par leur identifiant |
| CS-3 | suggestions ouvertes | choisir celle dont l'identifiant est une adresse | « Nom » porte « Paul Boucher »; « Courriel » reprend `paul.boucher@exemple.ca`; la liste se referme |
| CS-4 | ouverture d'un compte | taper « trem » dans « Nom affiché » | l'option « Tremblay, Julie » est proposée avec « Compte déjà ouvert : inf.tremblay » |
| CS-5 | idem | saisir « tremblay, julie » | un avertissement annoncé dit qu'un compte porte déjà ce nom (`inf.tremblay`); l'ouverture reste permise |
| CS-6 | idem | saisir « Nouvelle agente » | l'avertissement disparaît |
