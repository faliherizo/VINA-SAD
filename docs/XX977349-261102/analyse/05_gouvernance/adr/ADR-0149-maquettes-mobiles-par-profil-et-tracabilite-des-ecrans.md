# ADR-0149 — Maquettes mobiles par profil, traçabilité exigence → écran → essai, et états manquants comblés

- **Statut** : Proposé
- **Date** : 2026-11-27
- **Exigences** : Devis **6.8**, **6.9**, **10.1**, **16.18**, **18.6**, **23.6**, **23.7**, **23.12**; SGQRI 008 3.0 /
  WCAG 2.2 AA **2.4.6** (étiquettes descriptives), **3.3.1** (identification des erreurs), **3.3.3** (suggestion après
  erreur), **4.1.3** (messages d'état)
- **S'appuie sur** : ADR-0050, ADR-0078, ADR-0118 (tournée et coffre hors ligne), ADR-0085 (orientations), ADR-0103
  (confirmation avec preuve), ADR-0129 (MDM), ADR-0132 (Maestro), ADR-0140, ADR-0143 (formulaires), ADR-0146
  (espacements et cibles)
- **Stories** : US-551 (maquettes et validation), US-552 (états manquants), US-553 (proche qui change de personne)

## Contexte et problème

L'application Expo `telesoin-mobile` sert trois profils — usager, proche aidant (ou personnel d'un milieu de vie),
intervenant en tournée — dans une seule application, onglets choisis par le rôle. Ses écrans s'étaient constitués lot
par lot (F, F2, H, 7.6, terrain, MDM) sans maquette d'ensemble : la seule maquette mobile (SAD-06 de
`maquettes_pages.md`) était une proposition antérieure à la réalisation. On ne pouvait donc pas répondre, écran par
écran, à « l'application contient-elle tout ce dont on a besoin, et qu'est-ce qui le prouve? ».

En dressant l'inventaire, on a relevé des états que l'application ne gérait pas : une valeur de mesure illisible
ignorée en silence; un réseau perdu en cours de tournée sans effet visible (seule la carte se retirait); des échecs
d'envoi muets (accusé de lecture d'une fiche) ou non annoncés (messagerie, questionnaire, validation du mot de passe);
des boutons homonymes indiscernables au lecteur d'écran; et un proche qui accompagne deux personnes contraint de se
déconnecter pour passer de l'une à l'autre.

## Décision

1. **Maquettes en Markdown, un document par profil**, dans `04_maquettes/` à côté des maquettes web, avec le même
   gabarit par écran : statut (existant avec lien vers le fichier, créé, à faire), but, données, actions, états
   (chargement, vide, hors ligne, erreur, conflit), navigation, accessibilité (cibles, libellés, ordre de lecture),
   exigences, schéma ASCII portrait (et paysage quand la disposition change) : `maquettes_mobile.md` (index,
   conventions, écrans communs), `maquettes_mobile_usager.md`, `maquettes_mobile_proche.md`,
   `maquettes_mobile_intervenant.md`.
2. **Validation tenue dans un document** (`maquettes_mobile_validation.md`) : pour chaque exigence touchant le mobile,
   les écrans et les **essais nommés** qui la prouvent, dans trois familles — unitaire Node (`npm test`), Maestro sur
   émulateur, Playwright sur le rendu web d'Expo; puis les écarts, réalisés ou restants, chacun avec sa raison.
3. **Les états manquants à portée sont comblés dans le même changement** (US-552), la logique extraite hors de React
   pour être éprouvée sous Node : `src/local/valeur-de-mesure.ts` (refus qui dit quoi corriger, saisie gardée),
   `etatDuReseau` dans `src/intervenant/libelles.ts` (bandeau permanent hors ligne avec le nombre de saisies en
   attente); messages d'état annoncés (`alert` ou région vivante polie); `GrosBouton` accepte un `nomAccessible`
   pour distinguer les boutons homonymes.
4. **Le proche change de personne sans se déconnecter** (US-553) : « Changer de personne accompagnée » dans « Mon
   compte », pour tout compte qui accompagne (`estAccompagnant`, règle déplacée de `Connexion.tsx` vers
   `src/local/accompagnement.ts`); un seul écran `ChoisirLaPersonne` sert la connexion et le compte, personne affichée
   en tête et dite telle, suivis ouverts avant les terminés, état « liste indisponible ». Seul l'usager consulté
   change : l'utilisateur, donc l'imputation au journal, reste le proche; la liste vient toujours du serveur
   (`mes-acces`) et le serveur juge chaque lecture.

## Options écartées

- **Maquettes en images (SVG, PNG) ou dans un outil de conception** : elles ne se relisent pas en revue de code, ne se
  diffèrent pas et vieillissent sans qu'on le voie; le dépôt a déjà choisi le fil de fer Markdown pour le web.
- **Un seul document mobile** : les profils n'ont ni les mêmes onglets, ni le même rapport au hors ligne; les mêler
  aurait obligé chaque lecteur à trier. Les écrans communs restent dans l'index pour ne pas être copiés trois fois.
- **Ajouter un onglet « Personnes » pour le proche** : la barre est à sa borne de six onglets (essai de mise en page);
  le changement de personne est rare, il appartient au compte.
- **Rouvrir la connexion (mot de passe) pour changer de personne** : aucun gain de sécurité — la session est la même,
  c'est le consentement, vérifié par le serveur à chaque lecture, qui ouvre un dossier.
- **Désactiver « Envoyer » tant que la valeur n'est pas un nombre** : un bouton grisé ne dit pas pourquoi; une personne
  âgée y lit une panne. Le refus explicite répond à 3.3.1 et 3.3.3.
- **Bandeau hors ligne global (dans `App.tsx`) pour tous les profils** : l'usager a déjà le sien dans « Mes mesures »,
  et le sens diffère (file de mesures, file de saisies); un bandeau commun aurait doublé l'annonce.

## Conséquences

- Chaque nouvel écran mobile ajoute sa section de maquette et sa ligne de traçabilité; un écran sans essai y figure
  comme écart, non comme réussite.
- Essais ajoutés : `valeur-de-mesure.test.ts`, `accompagnement.test.ts`, `tournee.test.ts` (TO-01 à TO-03);
  Playwright `etats-des-ecrans-mobiles.spec.ts` (données `donnees/etats-des-ecrans-mobiles.json`), cas
  `src/local/essais/cas-d-essai-ecrans-mobiles.md`.
- Restent ouverts (validation § 2) : essais de comportement de l'assistant, du remplissage d'un questionnaire et des
  formulaires de visite; parcours Maestro de l'usager et du proche (la doublure ne sert que la tournée); accès retiré
  pendant la session, aujourd'hui lu comme « hors connexion »; démonstration sur appareils réels, TalkBack et
  VoiceOver (⛔ E-21, Q-23.2, Q-23.8).
- Aucun critère de la matrice ne passe à ✅ : la démonstration sur appareil réel demeure exigée là où l'organisme
  l'attend.
