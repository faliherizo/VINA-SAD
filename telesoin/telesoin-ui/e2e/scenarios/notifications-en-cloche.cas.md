# Cas e2e — Notifications en cloche (ADR-0268)

- **Exigence** : demande du 2026-12-14 — « voir les notifications dans un sous-menu à part, pas au-dessus de la page,
  avec nombre de notifications, sur la droite façon FB ou LinkedIn »; critères 6.5 et 6.7 du Devis (ADR-0095).
- **Écrans** : la barre de la coquille (cloche, pastille, panneau déroulant), `/routes`, `/accueil`.
- **Données** : `e2e/donnees/notifications-en-cloche.json`. Les notifications arrivent par le courtier STOMP simulé
  (`e2e/librairie/temps-reel-simule.ts`) sur la file individuelle, comme le serveur les pousse.
- **Contrôles à chaque état, à chaque largeur de `LARGEURS` (320 à 1680 px, S21 de 360 px compris)** : axe-core sans
  violation (WCAG 2.2 AA, SGQRI 008 3.0), aucun débordement horizontal, aucun recouvrement, aucun texte recouvert,
  cibles de 44 px (la coquille sert aussi l'espace usager grand public). Panneau ouvert : il tient dans la fenêtre,
  s'ouvre sous la cloche sans la recouvrir. Contraste calculé de la pastille, thème clair et thème sombre.

## Cas

| Cas | Profil | Situation | Action | Attendu |
|---|---|---|---|---|
| NC-1 | pilote | `/routes`, aucune notification | — | aucune liste en haut de page; la cloche se nomme « Notifications, aucune nouvelle », `aria-expanded="false"`, `aria-controls="panneau-des-notifications"`, sans pastille |
| NC-2 | pilote | idem | cliquer la cloche | le panneau « Notifications » s'ouvre sous la cloche et dit « Aucune notification »; le focus est sur son titre |
| NC-3 | pilote | panneau ouvert | Échap | le panneau se ferme, le focus revient à la cloche |
| NC-4 | pilote | panneau fermé | le serveur pousse l'intervention à planifier | la région polie annonce « Nouvelle notification : … » sans déplacer le focus; la pastille dit « 1 », la cloche « Notifications, 1 nouvelle »; rien ne s'affiche en haut de page |
| NC-5 | pilote | idem | la même notification arrive une seconde fois | la pastille reste à « 1 » |
| NC-6 | pilote | une notification | ouvrir la cloche | titre, corps, « 14 décembre, 9 h 15 », « Ouvrir » et « Masquer »; contraste de la pastille ≥ 4,5:1 (chiffre) et ≥ 3:1 (pastille sur la barre), en thème clair puis sombre |
| NC-7 | pilote | panneau ouvert | Tab depuis le titre : « Ouvrir », « Masquer », puis au-delà | le focus parcourt le panneau, puis en sort : le panneau se ferme (aucun piège, rien de masqué sous lui) |
| NC-8 | pilote | panneau ouvert | cliquer hors du panneau | le panneau se ferme |
| NC-9 | pilote | une notification; passer à `/accueil` par le rail | ouvrir la cloche, « Ouvrir » | `/routes` s'affiche, le panneau est fermé, la notification reste comptée |
| NC-10 | pilote | une notification | ouvrir la cloche, « Masquer » | la liste dit « Aucune notification », la pastille disparaît, le focus revient au titre du panneau |
| NC-11 | pilote | douze notifications arrivées | — | la pastille dit « 9+ », la cloche « Notifications, 12 nouvelles »; ouvert, le panneau défile en lui-même, sans faire déborder la page |
| NC-12 | pilote | douze notifications, panneau ouvert, S21 (360 × 800) puis portable (1280 × 800) | un message éphémère paraît (erreur), survolé | le bas du panneau reste au-dessus du message (il défile en lui-même), rien ne se recouvre, axe sans violation; message fermé, le panneau reprend toute la hauteur (`--ts-reserve-des-messages` à `0px`) |
