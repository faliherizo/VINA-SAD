# Cas e2e — US-581 : échanges sécurisés entre intervenants et avec les partenaires

- **Exigence** : Devis 10.1, 8.4 et 8.6; addenda 1, **Q35**; ADR-0182; maquette E16.
- **Écran** : `/echanges` et `/echanges/:fil`; comptes « intervenant » (Marie Gagnon), « pilote » (Paul Côté) et
  « partenaire » (Julie Cyr, EÉSAD de la Côte).
- **Données** : `e2e/donnees/echanges.json` — les discussions, les fils (groupe d'équipe, groupe transverse avec un
  partenaire, fil à deux), leurs messages, l'annuaire et un appel qui sonne, tels que le serveur les rend; lues par une
  doublure `librairie/echanges-simules.ts` à écrire avec la spécification (passe finale).
- **Contrôles à chaque état** : axe-core sans violation, aucun débordement horizontal, aucun recouvrement, cibles
  ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; sous 1024 px, un seul volet à la fois (liste, puis fil avec « Retour
  aux discussions »).
- **À faire à la passe finale** : écrire `scenarios/echanges.spec.ts` et la doublure, puis ajouter l'écran à la liste
  des écrans couverts par l'accessibilité et le recouvrement.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-E1 | intervenant, aucune discussion ouverte | ouvrir `/echanges` | « Groupes d’équipe » (SAD Est, « 2 non lu(s) »), « Groupes transverses » (Comité des plaies, « Appel en cours »), « À deux » (Luc Roy); « Choisissez une discussion »; le bouton de SAD Est se nomme « SAD Est, 2 message(s) non lu(s) » |
| CE-E2 | idem | taper « comi » dans « Rechercher dans vos échanges » | seule « Comité des plaies » reste dans la colonne |
| CE-E3 | idem | « Rechercher » sur « pansement » | « Messages trouvés : 1 »; le résultat conduit à `/echanges/{comite}` |
| CE-E4 | idem | ouvrir SAD Est | le fil (`role="log"`) montre les messages, « modifié » sur le second, « Réponse privée à Marie Gagnon » sur le troisième; l’annonce « Fil SAD Est ouvert. »; la pastille disparaît après relève |
| CE-E5 | fil SAD Est ouvert | « Répondre en privé » sur le message de Luc Roy, écrire, « Envoyer » | « Vous répondez en privé à Luc Roy : seule cette personne lira »; le message envoyé porte « Réponse privée à Luc Roy »; l’annonce « Message envoyé. » |
| CE-E6 | fil ouvert | réagir « Merci » | le bouton passe à « Merci (1) », `aria-pressed="true"` — la réaction à soi s’écrit, pas seulement en couleur |
| CE-E7 | fil ouvert, message à soi | « Modifier », changer le texte, « Enregistrer » | le message porte « modifié »; « Supprimer » le remplace par « Message supprimé par Marie Gagnon. », à sa place |
| CE-E8 | fil ouvert | joindre `plaie.pdf` et envoyer | « Télécharger plaie.pdf (… Kio) »; un fichier non analysé porte « non analysé par l’antivirus » |
| CE-E9 | pilote, Comité des plaies ouvert | « Gérer le groupe », inviter le compte de Julie Cyr | le panneau s’ouvre dans le flux, sans rien recouvrir; « Un compte de partenaire entre comme membre. »; « Julie Cyr est invité au groupe. » |
| CE-E10 | partenaire (Julie Cyr) | ouvrir `/portail-partenaire`, suivre « Échanges avec l’établissement » | `/echanges` ne montre que « Comité des plaies »; ni « Écrire à un collègue », ni « Nouveau groupe » |
| CE-E11 | intervenant, un appel sonne dans le Comité | ouvrir `/echanges` | « Appels entrants » : « Luc Roy vous appelle : ouvrir le fil »; dans le fil, « Rejoindre l’appel » et « Laisser sonner » |
| CE-E12 | 390 px, fil ouvert | « Retour aux discussions » | la colonne des discussions remplace le fil; jamais les deux superposés |
