# ADR-0268 — Notifications poussées derrière une cloche de la barre, en panneau déroulant

- **Statut** : Accepté
- **Date** : 2026-12-14
- **Exigences** : Devis **6.5** et **6.7** (la personne est avisée sur l'écran où elle se trouve); WCAG 2.2 AA /
  SGQRI 008 3.0 (1.4.3, 1.4.11, 2.1.2, 2.4.3, 2.4.11, 2.5.3, 2.5.8, 4.1.2, 4.1.3); demande du 2026-12-14 (« voir les
  notifications dans un sous-menu à part, pas au-dessus de la page, avec nombre de notifications, sur la droite façon
  FB ou LinkedIn »)
- **Modifie** : ADR-0095, § Interfaces (zone « Notifications » de la coquille)
- **S'appuie sur** : ADR-0146 (en-tête collé selon la largeur), ADR-0181 (coquille), ADR-0195 (barre d'une rangée du
  téléphone, tiroir superposé), ADR-0200 (jetons `--ts-*`)
- **Migration** : aucune; aucun point d'entrée ajouté ni modifié (`GET /api/notifications`, file STOMP
  `/user/queue/notifications` inchangés)

## Contexte et problème

ADR-0095 posait la zone « Notifications » **dans le flux de la page**, sous l'en-tête : chaque notification y
paraissait en ligne, avec « Ouvrir » et « Masquer ». Le choix évitait tout recouvrement, mais il repoussait le contenu
de chaque écran et donnait à la page un air chargé, daté : une liste d'avis en haut de chaque page n'est pas ce
qu'attend une personne habituée aux réseaux et aux outils de travail actuels, où les avis attendent derrière une
cloche qui en dit le nombre.

## Décision

1. **Une cloche dans la barre, à droite**, parmi les commandes (après « Tâches » et « Messages », avant la langue et
   le compte). Elle ne paraît qu'à qui un écran avisé est ouvert par le serveur (`/routes` ou `/agenda`, la même règle
   qui démarre la voie : `NotificationsPoussees.offertes`).
2. **Une pastille** dit le nombre de notifications non masquées : cachée à zéro, « 9+ » au-delà de neuf. Elle est
   décorative (`aria-hidden`) : le **nom accessible** de la cloche porte le compte en toutes lettres et commence par
   le libellé visible — « Notifications, 3 nouvelles » (2.5.3). Rouge des avis (`--ts-critique`) et chiffre en
   `--ts-texte-inverse` : contraste calculé par l'e2e, thème clair et sombre (≥ 4,5:1 pour le chiffre, ≥ 3:1 pour la
   pastille sur la barre).
3. **Un panneau déroulant ancré sous la cloche** (motif de divulgation : `aria-expanded`, `aria-controls`), région
   nommée « Notifications » : titre, liste (titre, corps, heure, « Ouvrir », « Masquer »), état vide « Aucune
   notification ». Il est **fixé** et placé par le calcul sous la cloche, aligné sur son bord droit; en fenêtre
   compacte (< 600 px), de bord à bord sous l'en-tête. Il défile en lui-même et ne fait jamais déborder la page.
4. **Focus et clavier.** L'ouverture porte le focus sur le titre du panneau; Échap ferme et rend le focus à la cloche;
   un clic hors de la cloche et du panneau ferme; **le focus qui sort du panneau le ferme** — ouvert, il recouvrirait
   le contrôle qui reçoit le focus (2.4.11). Aucun piège : la tabulation traverse le panneau puis continue. « Ouvrir »
   navigue et ferme; « Masquer » rend le focus au titre, le bouton ayant disparu.
5. **Un seul panneau à la fois** : l'état d'ouverture rejoint `EtatDeLaCoquille` (menu, compte, recherche); toute
   navigation referme.
6. **La région polie demeure**, hors de la cloche : l'arrivée d'une notification s'annonce sans déplacer le focus,
   panneau ouvert ou non (4.1.3).
7. **Téléphone.** La barre d'une rangée (ADR-0195) compte une cible de plus : avec la cloche, le sigle décoratif cède
   sa place sous 380 px (S21 compris), comme il le faisait déjà sous 360 px.

## Options écartées

- **Garder la zone dans le flux, repliable** : la page reste repoussée dès qu'un avis arrive; c'est précisément ce que
  la demande rejette.
- **Avis éphémères en bas à droite (la pile « Messages »)** : une notification de planification doit rester
  consultable jusqu'à ce qu'on la masque; la pile se ferme seule en 3 s (WCAG 2.2.1) et sert aux retours d'un geste.
- **Page « Notifications » dédiée** : un aller-retour pour lire une ligne; la cloche donne la même lecture sur place.
  Elle reste possible plus tard, en lien au pied du panneau, si l'historique grossit.
- **Dialogue modal** (`role="dialog"`, focus piégé, page inerte) : trop lourd pour un coup d'œil; LinkedIn et Facebook
  traitent ce panneau en menu non modal, et le refermer quand le focus en sort garde la page atteignable.
- **Panneau en position absolue sous la cloche** : il dépendait de l'en-tête, collé à certaines largeurs seulement
  (ADR-0146); entre 600 et 1023 px, il se décrochait de la barre au défilement.

## Conséquences

- La page ne se décale plus à l'arrivée d'un avis; le panneau ouvert recouvre la page **à dessein** (couche flottante,
  comme le tiroir du rail), et rien ne recouvre la cloche ni le panneau.
- Libellés ajoutés (`ecran.zone-des-notifications.cloche-aucune`, `cloche-une`, `cloche-plusieurs`,
  `aucune-notification`), en français et en anglais.
- Preuves : Karma `zone-des-notifications.spec.ts` (cloche, pastille, « 9+ », ouverture, Échap, clic extérieur, sortie
  du focus, placement, fenêtre compacte), `etat-de-la-coquille.spec.ts`, `notifications-poussees.spec.ts` › offre de la
  cloche, `app.spec.ts`; e2e `notifications-en-cloche.spec.ts` (cas `notifications-en-cloche.cas.md`, 320 à 1680 px,
  axe-core dans chaque état, contraste calculé clair et sombre), `notifications-poussees.spec.ts` et EF-6.7-3 adaptés.
- Le nom du composant (`ZoneDesNotifications`, sélecteur `ts-notifications-poussees`) et le préfixe de ses libellés
  sont gardés : les renommer toucherait le catalogue des libellés sans rien changer pour la personne.

## Révision du 2026-12-14 — le panneau et les messages éphémères

Le panneau et la pile des messages éphémères (bas droit, fermés seuls en 3 s) partagent le coin droit de l'écran :
sur téléphone, un message passait sur le bas du panneau ouvert. La coquille publie désormais la hauteur occupée par
la pile (`--ts-reserve-des-messages`, mesurée par `ResizeObserver`, `0px` quand elle est vide), et le panneau la
retranche de sa hauteur maximale : il s'arrête au-dessus et défile en lui-même. Écarté : faire passer le message
par-dessus le panneau (recouvrement admis), ou masquer les messages tant que le panneau est ouvert (une erreur
annoncée resterait invisible). Vérifié par le cas e2e NC-12 (S21 et portable), qui échoue sans la correction.
Le parcours de la cloche est filmé sur OVH (cas `OVH-6.5-2`) et repris à la diapositive 36 bis du profil intervenante.
