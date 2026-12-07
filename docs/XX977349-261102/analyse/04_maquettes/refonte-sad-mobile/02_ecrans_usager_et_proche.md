# Refonte SAD mobile — écrans de l'usager et du proche aidant (M11 à M16)

> Révision 2026-12-07. Suite de [`00_refonte_sad_mobile.md`](00_refonte_sad_mobile.md) (principes, système visuel,
> règles communes § 5). Mêmes conventions que [`01_ecrans_intervenante.md`](01_ecrans_intervenante.md) : rôle,
> zones numérotées, états, exigences, points d'entrée.

Règles propres à la personne suivie et au proche, en plus des règles communes :

- **Cibles de 56 points** (`cibleMinimale`), texte de 18 points, chiffres en 34 : population âgée, vue et gestes
  parfois diminués.
- **Six onglets au plus** (ADR-0149), un seul niveau d'imbrication. Avec six onglets de 65 px, le libellé actif
  n'est pas mis en gras faute de place : l'onglet actif est désigné par le trait supérieur, l'icône teintée et l'état
  « sélectionné » annoncé, jamais par la seule couleur.
- **Urgence toujours dite** : là où la personne peut écrire ou appeler, l'écran rappelle que l'application ne sert
  pas aux urgences (911, Info-Santé 811).
- **Lecture seule clairement dite** : ce que la personne ne peut pas modifier est présenté comme tel, avec la date de
  mise à jour et la source.

---

## M11 — Accueil

![M11](svg/M11-accueil-usager.svg)

Écran d'ouverture de l'usager (et du proche, sur la personne choisie). Il répond à *quand vient-on ?*, *qu'attend-on
de moi ?*, *ai-je un message ?*

| Zone | Contenu | Règle |
|---|---|---|
| ① | **Prochaine visite** : jour et heure approximative, intervenante et profession, service et durée; « Toutes mes visites » | 5.8; heure donnée « vers », la tournée pouvant bouger; un changement est annoncé (région polie) |
| ② | **À faire aujourd'hui** : mesures et questionnaires attendus, cochés quand faits; « Envoyer une mesure » (M12) | Rappels existants (`/rappels`) |
| ③ | Dernier message de l'équipe, non lu; « Lire et répondre » (M13) | 10.1 |
| ④ | « Appeler mon équipe »; rappel 911 et 811 | Appel par le système téléphonique, numéro de l'équipe fourni par le serveur |

**États** : aucune visite prévue (« Aucune visite prévue pour l'instant. Votre équipe vous appellera. »); visite
annulée (« La visite de 9 h est annulée » écrit, et la suivante); hors ligne (dernière information connue, datée).
**Exigences** : 5.8, 10.1, 4.3. **Points d'entrée** : `GET /api/espace-usager/{id}`,
`GET /api/communication/usagers/{id}/rappels`, `GET /api/communication/usagers/{id}/messages`;
`GET /api/espace-usager/{id}/prochaines-visites` (US-594, écart E-M1 comblé, [`03_validation.md`](03_validation.md) § 2).
« Appeler mon équipe » attend un numéro d'équipe servi au téléphone (écart E-M8).

---

## M12 — Mes mesures

![M12](svg/M12-mes-mesures.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Témoin « 1 en attente » quand une mesure n'est pas encore partie | Même principe que le témoin de l'intervenante |
| ② | Type de mesure (Tension, Poids, Glycémie… selon le plan), champs nommés en toutes lettres, unités écrites; « Envoyer à mon équipe » | Clavier numérique; valeur hors des bornes plausibles : message qui dit quoi vérifier, valeur gardée |
| ③ | Dernières mesures : quand, valeur, **état écrit** (En attente, Reçue) | La couleur ne fait que doubler le mot |

**États** : aucune mesure demandée au plan (« Votre équipe ne vous a pas demandé de mesures »); hors ligne (« Pas de
réseau : la mesure part dès le retour »); refus du serveur (motif affiché, saisie gardée).
**Exigences** : 4.1 (saisie par l'usager), 6.9. **Point d'entrée** : `POST /api/espace-usager/{id}/mesures`.

---

## M13 — Messages et appels

![M13](svg/M13-messages-et-appels.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | **Appel vidéo** planifié : heure, professionnelle; « Rejoindre l'appel » actif dix minutes avant | 5.8 (téléconsultation); hors de la fenêtre, le bouton est remplacé par « L'appel ouvrira à 13 h 50 » |
| ② | Fil unique avec l'équipe : auteur et heure sur chaque message, « Lu par l'équipe » | 10.1 |
| ③ | Rappel « Pas pour une urgence : composez le 911 »; champ « Votre message », « Envoyer » | Message gardé si l'envoi échoue |
| — | « Appeler mon équipe » | Comme M11 ④ |

**Exigences** : 10.1, 5.8. **Points d'entrée** : `GET`/`POST /api/communication/usagers/{id}/messages`,
`POST /api/communication/messages/{message}/lecture`, `GET /api/appels/usagers/{id}/ouverts`,
`GET /api/appels/usagers/{id}/correspondants`.

---

## M14 — Ma santé

![M14](svg/M14-ma-sante.svg)

Lecture seule, sous-titre « à jour le … ».

| Zone | Contenu | Règle |
|---|---|---|
| ① | **Allergies**, en évidence | 3.2 |
| ② | Médicaments en cours : nom, dose, posologie en mots | Pas d'abréviation (« 1 comprimé matin et soir », jamais « BID ») |
| ③ | Mon plan de soins : objectif, avancement, date de révision; « Lire mon plan » (M15) | 4.2 |
| ④ | Tendance des mesures sur sept jours, **résumée en phrase** sous le graphique | Le graphique a son équivalent textuel; aucune interprétation clinique |

**Exigences** : 3.2, 4.1 (lecture), 4.2. **Point d'entrée** : `GET /api/espace-usager/{id}/sante`.

---

## M15 — Documents

![M15](svg/M15-documents.svg)

Réunit ce que l'équipe remet : plans, fiches d'enseignement, questionnaires.

| Zone | Contenu | Règle |
|---|---|---|
| ① | **Plan de soins remis** : date, « Nouveau »; « Lire et confirmer » (prise de connaissance) | 4.2; la confirmation est datée et visible de l'équipe |
| ② | Fiches d'enseignement : titre, **Lue** / **À lire** | Lecture marquée à l'ouverture |
| ③ | Questionnaires à remplir : nom, nombre de questions, échéance; « Remplir » | 4.3; reprise possible (brouillon) |

Filtres **À lire (n)** / **Toutes (n)** sur les fiches (US-595).
**Réalisation** (US-594, US-595) : onglet « Fiches » (« Mes fiches et questionnaires »), section choisie en tête. La zone ①
n'est pas construite : ADR-0179 a écarté la remise du plan par l'espace usager (addenda 1, Q19); le plan se remet en
PDF/A-2b depuis l'écran des plans de l'intervenante.
**Exigences** : 4.2, 4.3, 3.7. **Points d'entrée** : `GET /api/education/usagers/{id}/remises`,
`POST /api/education/remises/{remise}/lecture`, `GET /api/plans-d-intervention/usagers/{usager}/{plan}/remise`,
`POST /api/espace-usager/{id}/questionnaires/{code}`.

---

## M16 — Proche aidant : la personne accompagnée

![M16](svg/M16-proche-aidant.svg)

| Zone | Contenu | Règle |
|---|---|---|
| ① | Une carte par personne accompagnée : nom, lien, **ce que le consentement permet**, échéance; « Voir Louise » | 16.18; un seul proche, une seule personne : l'écran est sauté et M11 s'ouvre directement |
| ② | Le consentement est écrit en clair (« Visites et messages seulement ») | Les onglets offerts suivent le consentement : un onglet non consenti n'apparaît pas |
| ③ | Une fois la personne choisie, bandeau **« Vous consultez : Louise Tremblay — Changer »** sous le titre de chaque écran | Le proche ne confond jamais deux personnes |
| ④ | « Ce que vous ne voyez pas » et « Mes consentements » (révocation par le proche) | Transparence sur les limites |

**États** : consentement expiré (carte « Consentement échu le … — demandez à l'équipe de le renouveler », sans
accès); aucune personne (« Aucune personne ne vous a donné accès »).
**Exigences** : 16.18, 10.1. **Points d'entrée** : `GET /api/espace-usager/mes-acces`,
`GET /api/espace-usager/{id}/consentement-aide`, `GET /api/registre-usagers/{id}/mes-consentements`,
`POST /api/suivis/consentements/{acces}/revocation`.
