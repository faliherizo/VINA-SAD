# Cas d'essai — critère 7.6 : confirmer une visite avec preuve, à l'écran de l'intervenant

- **Exigence** : Devis 7.6 — la confirmation d'un service par un mécanisme à preuve, selon ce que l'établissement offre
  (ADR-0103).
- **Objet essayé** : `ConfirmerAvecPreuve` (`src/ecrans/ConfirmerAvecPreuve.tsx`), dans « Ma tournée ».
- **Essais** : rendu web d'Expo, `telesoin-ui/e2e/mobile-natif/confirmer-avec-preuve.spec.ts` (Playwright,
  `playwright.mobile.config.ts`); données `telesoin-ui/e2e/mobile-natif/donnees/confirmer-avec-preuve.json`. Les règles
  de composition de la preuve ont leurs essais Node, `src/intervenant/essais/preuves.test.ts`.
- **Doublures** : le serveur est simulé; la position vient du navigateur, permission accordée, refusée, ou position
  indisponible.
- **Non éprouvé — à démontrer sur appareil physique** : aucun essai n'a été fait sur un téléphone ou une tablette réels,
  Android ou iOS. Restent à constater : le tracé au doigt (précision, conflit avec le défilement de l'écran), les
  fenêtres de permission du système et la position du GPS, la rotation pendant une saisie, le clavier logiciel,
  TalkBack et VoiceOver. Le rendu web n'est pas le rendu natif : le critère 7.6 ne peut pas s'en réclamer davantage.

| Cas | Situation de départ | Geste | Résultat attendu |
|---|---|---|---|
| CP-00 | Compte portant `ROLE_TS_INTERVENANT` | Se connecter | « Ma tournée » s'ouvre, sans « Qui accompagnez-vous ? » ni relevé propre à l'usager; sans trousseau (web), l'écran le dit |
| CP-01 | Fiche d'une visite ouverte | Lire la section | L'avis sur le réseau et la file, et le bouton d'ouverture; aucune lecture n'est partie |
| CP-02 | Lecture lente | Ouvrir | « Lecture des mécanismes offerts… » annoncé, puis les mécanismes |
| CP-03 | Le serveur offre les trois mécanismes mobiles, l'appel de confirmation et un mécanisme inconnu | Ouvrir | Trois boutons radio, dans l'ordre du serveur, le premier choisi; ni l'appel ni l'inconnu |
| CP-04 | Le serveur n'offre que l'appel de confirmation, ou rien | Ouvrir | « Aucun mécanisme… »; aucun bouton de confirmation |
| CP-05 | Service déjà confirmé | Ouvrir | « Ce service est déjà confirmé. »; aucun bouton de confirmation |
| CP-05a | Service non confirmé, champ `serviceRendu` omis par le serveur | Ouvrir | Les mécanismes et le bouton de confirmation; jamais « déjà confirmé » (`preuves.test.ts`) |
| CP-06 | Le serveur répond 500, 403, ou l'appareil est hors ligne | Ouvrir | « Le serveur ne répond pas… », bouton « Réessayer » et, si la tournée a emporté des mécanismes, « Mettre en file avec sa preuve » (US-477) |
| CP-07 | Aucun statut de réalisation choisi | Confirmer | « Choisissez le statut de réalisation. »; rien ne part |
| CP-08 | Mécanisme « par l'intervenant » | Confirmer | Constat envoyé sans preuve; succès annoncé; plus aucun bouton de confirmation |
| CP-09 | Signature, tracé | Tracer, écrire le nom, choisir « Son représentant », confirmer | Tracé borné au cadre 300 × 150, nom, qualité envoyés; récapitulatif lu avant |
| CP-10 | Signature, nom écrit **avant** de tracer | Tracer, confirmer | Le nom et la qualité restent; la preuve part complète |
| CP-11 | Signature, nom tapé | Choisir « Taper son nom », confirmer | Signature sans tracé (`null`); l'attestation est dite |
| CP-12 | Signature sans nom, puis tracé trop court | Confirmer | Le manque est dit; rien ne part |
| CP-13 | Signature tracée | « Effacer le tracé », confirmer | Zone vide annoncée; rien ne part |
| CP-14 | Signature tracée | Passer à « Taper son nom », puis revenir à « Tracer » | La zone est vide **et** le tracé ne part pas : on n'envoie jamais un tracé qui ne se voit plus |
| CP-15 | Signature tracée, mécanisme changé puis repris | Confirmer | Même règle qu'à CP-14 |
| CP-16 | Géolocalisation, permission accordée | Relever, confirmer | Avis lu avant; position et incertitude envoyées |
| CP-17 | Géolocalisation, permission refusée par la personne au système | Relever, confirmer | Refus dit; `PERMISSION_REFUSEE` sans coordonnée |
| CP-18 | Géolocalisation | « Confirmer sans partager ma position », confirmer | `PERMISSION_REFUSEE`, sans que l'appareil soit interrogé |
| CP-19 | Géolocalisation, position indisponible | Relever, confirmer | Indisponibilité dite; `POSITION_INDISPONIBLE` sans coordonnée |
| CP-20 | Géolocalisation sans relevé | Confirmer | « Relevez votre position… »; rien ne part |
| CP-21 | Le serveur refuse avec une explication (422) | Confirmer, corriger, confirmer | L'explication est rendue telle quelle, la saisie reste, la reprise réussit |
| CP-22 | Le serveur refuse sans explication (500) | Confirmer | « Confirmation refusée (500) »; le bouton redevient actif |
| CP-23 | Le réseau tombe entre l'ouverture et la confirmation | Confirmer | L'absence de réseau est dite en français; « Mettre en file avec sa preuve » est offert, rien n'entre en file sans ce geste (US-477) |
| CP-24 | Envoi en cours | Toucher deux fois | Un seul envoi; le bouton est inactif et occupé |
| CP-25 | Chaque état (fermé, choix, tracé, nom tapé, position, refus, confirmé, indisponible, aucun mécanisme) | — | axe-core sans violation |
| CP-26 | Téléphone et tablette, portrait et paysage | Ouvrir la signature puis la position | Aucun débordement, aucun recouvrement; toute cible d'au moins 44 px et dans la fenêtre |
| CP-27 | Tourner l'appareil pendant une saisie | Passer du portrait au paysage | Nom et façon de signer conservés |
| CP-28 | Clavier seul | Tabulation et Entrée (le rendu web ne relaie pas Espace aux boutons radio) | Choisir, signer du nom tapé et confirmer sans pointeur |
