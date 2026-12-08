# Cas e2e — US-574 : page des demandes (file, listes d'attente, orientations) et demande traitée dans le flux

- **Exigence** : Devis 2.1 à 2.6, 3.1 et 3.3; maquette E02, E03 (et E04 par le lien de la réception); question
  Q-E02-1 (filtre par territoire); ADR-0181, note 7.
- **Écrans** : `/demandes`, `/demandes/listes-d-attente`, `/demandes/orientations`, l'ancienne adresse
  `/listes-d-attente` (qui y renvoie) et `/demandes/{demande}`; compte « pilote » (toutes les vues) puis
  « inscription » (sans orientations).
- **Données** : `e2e/donnees/page-des-demandes.json` — les demandes fictives de « Boucher, Sophie » (urgente, échue,
  incomplète, territoire `CN-EST`) et « Gagnon, Robert » (assignée, sans territoire) de la doublure des demandes
  (`librairie/demandes-simulees.ts`), les territoires `CN-EST` et `CN-OUEST` de la doublure du socle organisationnel.
  Seul point d'entrée nouveau : le paramètre `territoire` de `GET /api/demandes`, que la doublure filtre et valide.
- **Contrôles à chaque état** : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement, aucun
  recouvrement, cibles ≥ 44 px, aux largeurs 390, 768, 1280 et 1680; « Urgente », « échue », « Incomplète » et la
  vue active sont dits en mots ou par la graisse et le trait, jamais par la seule couleur.

| Cas | Situation | Action | Attendu |
|---|---|---|---|
| CE-574-01 | `/demandes`, compte « pilote » | — | un seul `h1` « Demandes de services »; navigation « Vues de la page Demandes » : « File de travail » (`aria-current="page"`), « Listes d'attente », « Orientations à traiter (0) »; tableau légendé « Demandes — Toutes », sept en-têtes de colonne; la rangée de Boucher dit « Urgente », « échue » et « Incomplète : Ordonnance de soins de plaie »; « 2 demande(s) affichée(s) sur 2. » |
| CE-574-02 | File | « Urgentes (1) » | bouton `aria-pressed="true"`; légende « Demandes — Urgentes »; une rangée |
| CE-574-03 | File | Territoire « Capitale-Nationale Est » | requête `GET /api/demandes?…&territoire=CN-EST`; seule Boucher reste; « 1 demande(s) affichée(s) sur 1. » annoncé |
| CE-574-04 | File | Territoire « Capitale-Nationale Ouest » | « Aucune demande dans cette catégorie. »; filtres conservés |
| CE-574-05 | En-tête | « Recevoir une demande » | le formulaire s'insère sous l'en-tête (`aria-expanded="true"`), focus sur « Nom de l'usager »; la liste « Territoire » propose les territoires de l'établissement; « Annuler » rend le focus au bouton |
| CE-574-06 | Réception | nom « Zzinconnu » (la doublure du registre ne trouve aucun nom en « zz »), « Chercher l'usager » | « Aucun usager du registre ne porte ce nom… » et le lien « Rechercher ou inscrire un usager au registre » vers `/registre-usagers` (E04) |
| CE-574-07 | Réception | Boucher, service, provenance, priorité, équipe, territoire « Capitale-Nationale Est », objet; « Enregistrer la demande » | « Demande de Boucher, Sophie reçue. »; le formulaire se ferme, focus sur « Recevoir une demande »; « Toutes (3) » |
| CE-574-08 | Vue « Listes d'attente » | lien de la vue | adresse `/demandes/listes-d-attente`; titre de l'onglet « Listes d’attente — VINA TÉLÉSOIN »; un seul `h1` (celui de la page); service « Soins infirmiers » : Gagnon, « 12 jour(s) d'attente » |
| CE-574-09 | Ancienne adresse `/listes-d-attente` | ouverture directe | renvoyée vers `/demandes/listes-d-attente`, la vue active |
| CE-574-10 | Vue « Orientations à traiter » | lien de la vue | adresse `/demandes/orientations`; « Aucune orientation n'attend la réponse de vos équipes. » |
| CE-574-11 | File | lien « Boucher, Sophie » | `/demandes/{demande}` : un seul fil d’Ariane, celui de la coquille, qui finit sur « Demande de services »; pastilles « Priorité Urgente » (la priorité nommée « Urgente » ne se redit pas), « Reçue », « Non assignée », « échue »; barre `role="toolbar"` « Traiter la demande » |
| CE-574-12 | Demande | « Assigner » | le panneau « Assigner » s'ouvre dans le flux (à droite à 1280 et 1680, sous la barre à 768 et 390), focus sur son titre; « Annuler » le referme et rend le focus à « Assigner » |
| CE-574-13 | Demande | « Autres gestes » puis « Suspendre » | les autres gestes se déplient sous la barre, sans rien recouvrir; l'étiquette dit « Motif (obligatoire) »; confirmé sans motif : le refus du serveur s'affiche, la saisie reste; avec le motif : « « Suspendre » enregistré. » et l'historique (trois dernières lignes) le montre |
| CE-574-14 | Demande, historique de plus de trois lignes | « Voir tout l'historique (n lignes) » | toutes les lignes; `aria-expanded="true"` |
| CE-574-15 | Compte « inscription » | `/demandes` | « Recevoir une demande » et « Listes d'attente » offerts, pas « Orientations à traiter »; sur la demande, ni barre de gestes ni formulaire de commentaire |
