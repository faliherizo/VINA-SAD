# Profil administration de l'établissement — démonstration

> Scénario de démonstration filmé de la campagne finale **US-628**, écrit comme une présentation : une
> diapositive par exigence montrée. Méthode, ordre du film et contrôles automatiques : [README](README.md).
> Données et narration (source unique, lue par le futur spec) : [`donnees/profil-administration.json`](donnees/profil-administration.json).

## Le profil

| | |
|---|---|
| Compte de démonstration | `admin.capitale` — Administratrice des accès (établissement SQ-CN) (clé `administration` de `e2e/ovh/donnees/comptes-ovh.json`; mot de passe lu là, jamais recopié) |
| Rôles (`Role`, domaine) | `ROLE_TS_ADMINISTRATION` |
| Source du compte | Liquibase `022-comptes-de-demonstration.sql` ; `Role.java` (« ne donne accès à aucune donnée de santé ») ; groupe « Administration » du plan de navigation |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 2 du film : l'établissement se configure, sans développement |
| Écrans ouverts au profil | 34 écrans (`OVH-A-4`), dont `/referentiels`, `/libelles-de-l-interface`, `/parametres`, `/parametres-locaux`, `/cycles-de-vie`, `/dictionnaire-des-interventions`, `/regles-des-types-de-partenaires`, `/signatures/regles` |

**Préalables** (hors champ, par l'API) :

- Le Territoire Nord reçoit, hors champ, sa propre règle de repos (10 heures) pour les diapositives 6 et 7, puis revient à la valeur héritée : sans elle, tous les lieux vaudraient le défaut du module.

**Remise en état** (rien n'est perdu sur la démonstration, règle 4 de `e2e/ovh/campagne-ovh.md`) :

- Chaque libellé, valeur, paramètre et cycle de vie touché revient à son état d'origine dans la diapositive même (gestes filmés « remettre »).
- La règle de cosignature des PTI (diapositive 12) reste publiée jusqu'à la cosignature du pilote (acte 6) ; elle est rétablie après le film, hors champ, par l'API (`motifDeRetour`).
- La valeur, la profession et la correspondance ajoutées sont désactivées ou fermées dans la diapositive (rien ne se supprime : c'est l'historique qui le garde).

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Solution et documentation en français | 1.1 | `/accueil` | 45 s |
| 2 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/referentiels` | 70 s |
| 3 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/referentiels` | 80 s |
| 4 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/libelles-de-l-interface` | 75 s |
| 5 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/parametres` | 60 s |
| 6 | Paramètres distincts par territoire ou unité administrative | 1.3 | `/parametres-locaux` | 60 s |
| 7 | Paramètres distincts par territoire ou unité administrative | 1.3 | `/parametres-locaux` | 65 s |
| 8 | Intégration progressive des professions, programmes et territoires | 12.1, 1.2 | `/referentiels` | 70 s |
| 9 | Évolution du modèle sans compromettre l'historique | 12.2 | `/cycles-de-vie` | 60 s |
| 10 | Dictionnaire configurable des interventions et services | 11.4 | `/dictionnaire-des-interventions` | 70 s |
| 11 | Types de prestataires et règles propres à chacun | 8.3 | `/regles-des-types-de-partenaires` | 85 s |
| 12 | Signature, approbation et cosignature | 4.8 | `/signatures/regles` | 55 s |
| 13 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | 1.2 | `/signatures/regles` | 40 s |
| | **Total** | | | **13 min 55 s** |

## Diapositive 1 — Solution et documentation en français (critère 1.1)

**Ce que montre la diapositive** : L'administratrice de l'établissement se connecte par l'écran réel et arrive à son accueil, en français.

- **Carton-titre** (4 s, README § 4.1) : « 1.1 — Solution et documentation en français » — profil administration — DEMO-ADM-01.
- **Écran** : `/accueil` — titre « Bonjour ».
- **État de départ** : Écran de connexion de l'application, ouvert par la déconnexion du profil précédent (menu du compte → « Se déconnecter »), ou, pour le tout premier profil du film, par l'adresse `/connexion`.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Sur l'écran de connexion de l'application (`/connexion`), taper l'identifiant `admin.capitale` caractère par caractère, puis le mot de passe de démonstration (lu dans comptes-ovh.json), et choisir « Se connecter » | Le formulaire rempli (mot de passe masqué), puis le bouton activé | L'administratrice de l'établissement de la Capitale-Nationale se connecte. Elle configure l'établissement ; elle ne voit aucune donnée de santé. |
| 2 | Laisser l'accueil se charger, sans aucun geste | L'accueil de l'administratrice : ses menus de configuration, aucun écran clinique | Voici ce qui l'attend en arrivant. |
| 3 | Survoler la barre de navigation, une rubrique après l'autre, puis ouvrir la rubrique « Administration » | Les rubriques du profil, en français, et seulement elles ; puis les réglages de l'administration, rangés par famille | La navigation ne propose que ce que son rôle lui ouvre, en français. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Après « Se connecter », l'adresse n'est plus `/connexion` ni `/` (la vitrine n'apparaît jamais).
- `<html lang="fr">` ; le titre de niveau 1 de l'accueil est visible au moins 4 s.
- Le menu ouvert ne contient que des entrées du profil (comparées à `e2e/ovh/donnees/acces-par-profil.json`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La page de l'administration reste à l'écran ; la diapositive suivante part d'elle par le rail.

## Diapositive 2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Une valeur de liste se renomme sans développement ; un libellé vide est refusé ; l'original revient.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-02.
- **Écran** : menu Administration → `/referentiels` — titre « Référentiels ».
- **État de départ** : Accueil de l'administratrice.
- **Reprend** : `OVH-1.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Référentiels », puis choisir la liste « Types d'absence » | Les valeurs de la liste, paginées | L'administratrice ouvre les référentiels, sans aucun développement, et choisit la liste des types d'absence. |
| 2 | « Modifier » sur la première valeur | La fenêtre de modification, libellé prérempli | Elle ouvre la première valeur de la liste pour en modifier le libellé. |
| 3 | Effacer le libellé (touche par touche), « Enregistrer » | « Veuillez renseigner ce champ. » sous le libellé ; la fenêtre reste ouverte | Elle efface le libellé et enregistre : un libellé vide est refusé, la fenêtre reste ouverte. |
| 4 | Taper le libellé d'origine suivi de « (renommé) », « Enregistrer » | La liste affiche le nouveau nom | Elle écrit un nouveau libellé et enregistre : la liste affiche aussitôt le nouveau nom. |
| 5 | « Modifier » de nouveau, remettre le libellé d'origine, « Enregistrer » | La liste comme au départ | Elle remet ensuite le libellé d'origine, et la liste revient comme avant. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le libellé vide ne s'enregistre pas (champ obligatoire), la fenêtre reste ouverte.
- La valeur finale égale la valeur lue au départ.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La liste « Types d'absence » reste ouverte pour la diapositive suivante.

## Diapositive 3 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Une valeur s'ajoute à une liste, un code en double est refusé, puis la valeur se désactive.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-03.
- **Écran** : menu Administration → `/referentiels` — titre « Référentiels ».
- **État de départ** : Liste « Types d'absence », laissée par la diapositive 2.
- **Reprend** : `OVH-1.2-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Ajouter une valeur » ; taper le libellé français, le libellé anglais et le code (suffixés), « Enregistrer » | Le formulaire rempli, champ par champ, puis la confirmation | Elle ajoute une valeur : un libellé en français, un libellé en anglais et un code, puis elle enregistre. |
| 2 | Avancer dans la pagination jusqu'à la nouvelle valeur (pas à pas, tenue sur chaque page) | La nouvelle valeur, active | Elle retrouve la nouvelle valeur dans la liste. |
| 3 | « Ajouter une valeur » avec le même code, « Enregistrer » | « existe déjà » : le doublon est refusé, avec la raison | Elle tente d'ajouter une seconde valeur avec le même code : l'écran refuse le doublon et dit pourquoi. |
| 4 | « Annuler » | La fenêtre se referme ; l'avis de refus reste à l'écran, et rien n'a été ajouté | Elle annule ce second ajout. |
| 5 | « Désactiver » sur la nouvelle valeur | La valeur marquée désactivée ; le bouton « Réactiver » paraît | Elle désactive enfin la nouvelle valeur : elle n'est plus proposée, et le bouton pour la réactiver paraît. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le message « existe déjà » est visible.
- La valeur ajoutée finit désactivée (jamais supprimée).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La liste reste ouverte ; la suite passe par le menu.

## Diapositive 4 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Un libellé du menu se renomme, se voit aussitôt dans la navigation, puis revient au libellé livré.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-04.
- **Écran** : menu Administration → `/libelles-de-l-interface` — titre « Libellés de l'interface ».
- **État de départ** : Référentiels.
- **Reprend** : `OVH-1.2-3` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Libellés de l'interface » | La liste des libellés et leur valeur livrée | Les libellés de l'interface aussi se configurent. L'administratrice ouvre leur écran. |
| 2 | Taper la clé `coquille.rubrique.administration` dans la recherche, « Rechercher » | Le libellé `coquille.rubrique.administration` | Elle cherche, par sa clé, le libellé de l'entrée Administration du menu. |
| 3 | « Modifier » ; taper « Gestion » en français | Le champ rempli | Elle modifie son texte en français et écrit : Gestion. |
| 4 | « Enregistrer » ; pointer la barre de navigation | Le menu affiche « Gestion » | Elle enregistre : la navigation affiche aussitôt Gestion à la place d'Administration. |
| 5 | Ouvrir l'historique du libellé | Le changement consigné, avec l'auteure et la date | Elle ouvre l'historique du libellé : le changement y est consigné. |
| 6 | « Revenir au libellé livré » | Le menu affiche de nouveau « Administration » | Elle revient au libellé livré, et le menu affiche de nouveau Administration. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Le menu montre « Gestion » puis « Administration ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : L'écran des libellés reste ouvert.

## Diapositive 5 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Les paramètres sont typés et bornés : une valeur hors bornes est refusée, rien ne part au serveur.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-05.
- **Écran** : menu Administration → `/parametres` — titre « Paramètres ».
- **État de départ** : Libellés de l'interface.
- **Reprend** : `OVH-1.2-4` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Paramètres » | Les paramètres, groupés par module, chacun avec son type et ses bornes | L'administratrice ouvre les paramètres de l'établissement. Chacun est typé, et borné. |
| 2 | Dans « Note tardive au-delà de », taper 30 | La valeur saisie sous le minimum de 60 | Pour le délai d'une note tardive, elle saisit trente minutes, sous le minimum de soixante. |
| 3 | « Fixer » | Le refus sous le champ, qui rappelle le minimum de 60 ; aucune requête n'est envoyée | Elle tente de fixer la valeur : elle est refusée, et rien ne part au serveur. |
| 4 | Recharger la page (F5) | La valeur en vigueur, inchangée | Elle recharge la page : la valeur en vigueur n'a pas changé. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Aucune requête `PUT`/`POST` vers `/api/administration/parametres` pendant le geste « fixer ».
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les paramètres restent ouverts.

## Diapositive 6 — Paramètres distincts par territoire ou unité administrative (critère 1.3)

**Ce que montre la diapositive** : Chaque territoire et chaque unité disent leur valeur et sa provenance.

- **Carton-titre** (4 s, README § 4.1) : « 1.3 — Paramètres distincts par territoire ou unité administrative » — profil administration — DEMO-ADM-06.
- **Écran** : menu Administration → `/parametres-locaux` — titre « Paramètres par territoire ».
- **État de départ** : Paramètres.
- **Reprend** : `OVH-1.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Paramètres par territoire » | Une carte par règle : l'établissement, puis ses territoires et leurs unités | Des paramètres distincts par territoire : l'administratrice ouvre l'écran des paramètres par territoire. |
| 2 | Défiler jusqu'à « Règle de travail : repos d'au moins (heures) » | La règle et sa valeur par lieu | Elle s'arrête sur la règle du repos minimal entre deux journées. |
| 3 | Pointer la valeur de l'établissement | Valeur et provenance : « défaut du module » | L'écran montre d'abord la valeur de l'établissement. |
| 4 | Pointer le Territoire Nord | Dix heures, « fixée pour le territoire » | Puis celle du Territoire Nord : dix heures, sa propre valeur. |
| 5 | Pointer le CLSC du secteur Nord | Dix heures, héritées du territoire | Le CLSC du secteur Nord, une unité de ce territoire, hérite de ces dix heures. |
| 6 | Pointer la provenance, entre parenthèses, à côté de chaque valeur | « défaut du module » pour l'établissement, « fixée pour le territoire » pour le territoire et son unité | Chaque valeur dit sa provenance : ici, le défaut du module pour l'établissement, et la valeur du territoire pour l'unité. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- Trois niveaux visibles, chacun avec sa provenance.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : La règle reste ouverte pour la diapositive suivante.

## Diapositive 7 — Paramètres distincts par territoire ou unité administrative (critère 1.3)

**Ce que montre la diapositive** : Une unité reçoit sa propre valeur, puis revient à la valeur héritée ; l'historique garde les deux gestes.

- **Carton-titre** (4 s, README § 4.1) : « 1.3 — Paramètres distincts par territoire ou unité administrative » — profil administration — DEMO-ADM-07.
- **Écran** : menu Administration → `/parametres-locaux` — titre « Paramètres par territoire ».
- **État de départ** : Règle du repos minimal, laissée par la diapositive 6.
- **Reprend** : `OVH-1.3-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | « Modifier » la valeur du CLSC du secteur Nord | Le champ de l'unité | Elle modifie la valeur propre au CLSC du secteur Nord. |
| 2 | Taper 11 | 11 heures saisies | Elle saisit onze heures. |
| 3 | « Enregistrer » | Onze heures, « fixée pour l'unité » | Elle enregistre : la provenance de la valeur devient l'unité. |
| 4 | « Modifier » de nouveau, puis « Revenir à la valeur héritée » | Dix heures, « fixée pour le territoire » | Puis elle revient à la valeur héritée du territoire. |
| 5 | Déplier l'historique de l'unité | Les deux gestes, datés, avec leur auteure, le plus récent en tête | L'historique de l'unité garde la trace de ces gestes. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La provenance passe à « fixée pour l'unité », puis revient à la valeur du territoire.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les paramètres par territoire restent ouverts.

## Diapositive 8 — Intégration progressive des professions, programmes et territoires (critères 12.1 et 1.2)

**Ce que montre la diapositive** : Une profession s'ajoute au référentiel puis se désactive ; les paramètres des modules se lisent en mots.

- **Carton-titre** (4 s, README § 4.1) : « 12.1 — Intégration progressive des professions, programmes et territoires · 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-08.
- **Écran** : menu Administration → `/referentiels` — titre « Référentiels ».
- **État de départ** : Paramètres par territoire.
- **Reprend** : `OVH-12.1-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Référentiels », liste « Professions » | Les professions de l'établissement | L'administratrice ouvre les référentiels, et choisit celui des professions. |
| 2 | « Ajouter une valeur » : « Kinésiologue de la démonstration », code `KIN_DEMO` | Le formulaire rempli | Elle y ajoute une valeur : une nouvelle profession, kinésiologue, avec son code. |
| 3 | « Enregistrer » | La profession au référentiel, active | Elle l'enregistre : la profession paraît au référentiel, active. |
| 4 | « Désactiver » | La valeur reste, marquée désactivée | Elle la désactive : la valeur reste au référentiel, désactivée. |
| 5 | Menu Administration → « Paramètres », module « Conservation, gel et épuration des données » | Chaque paramètre sous le nom de son module, en mots | Elle ouvre les paramètres des modules : chacun se lit en mots, sous le nom de son module, comme la durée de conservation des archives. |
| 6 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La profession finit désactivée.
- Le paramètre « Durée de conservation des archives » est lisible sous son module.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les paramètres restent ouverts.

## Diapositive 9 — Évolution du modèle sans compromettre l'historique (critère 12.2)

**Ce que montre la diapositive** : Un cycle de vie évolue par version publiée ; la version précédente reste à l'historique.

- **Carton-titre** (4 s, README § 4.1) : « 12.2 — Évolution du modèle sans compromettre l'historique » — profil administration — DEMO-ADM-09.
- **Écran** : menu Administration → `/cycles-de-vie` — titre « Cycles de vie ».
- **État de départ** : Paramètres.
- **Reprend** : `OVH-12.2-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Cycles de vie » | La version en vigueur et ses états | L'administratrice ouvre les cycles de vie : la version en vigueur s'affiche. |
| 2 | Renommer l'état « Prise en charge » en « Prise en charge (démonstration) », « Publier la version » | La version suivante, en vigueur | Elle renomme l'état Prise en charge et publie la version suivante : elle entre en vigueur. |
| 3 | Pointer les versions antérieures | La version précédente, citée parmi les versions antérieures | La version précédente reste à l'historique. |
| 4 | Remettre « Prise en charge », « Publier la version » | Une version de plus, avec le libellé d'origine | Elle republie ensuite le libellé d'origine, dans une version de plus. |
| 5 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La version publiée entre en vigueur, la précédente est citée aux versions antérieures ; la dernière porte le libellé d'origine.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les cycles de vie restent ouverts.

## Diapositive 10 — Dictionnaire configurable des interventions et services (critère 11.4)

**Ce que montre la diapositive** : Le dictionnaire des interventions se configure : définition, correspondance à une nomenclature, fermeture.

- **Carton-titre** (4 s, README § 4.1) : « 11.4 — Dictionnaire configurable des interventions et services » — profil administration — DEMO-ADM-10.
- **Écran** : menu Administration → `/dictionnaire-des-interventions` — titre « Dictionnaire des interventions et des services ».
- **État de départ** : Cycles de vie.
- **Reprend** : `OVH-11.4-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Dictionnaire des interventions » | Les entrées du dictionnaire | L'administratrice ouvre le dictionnaire des interventions et des services. |
| 2 | « Définir » un type d'intervention (« Autre », ou le premier dont la nomenclature est libre), taper sa définition | La définition saisie | Elle définit un type d'intervention : ce qu'il recouvre. |
| 3 | « Enregistrer la définition » | La définition à l'entrée | Elle enregistre la définition. |
| 4 | « Ajouter une correspondance » : une nomenclature de l'établissement, code `DEMO`, valide depuis hier | Le formulaire rempli | Elle lui ajoute une correspondance dans une nomenclature de l'établissement, avec son code, valide depuis hier. |
| 5 | « Ajouter la correspondance » | La correspondance à l'entrée, en vigueur | Elle l'ajoute : la correspondance paraît à l'entrée. |
| 6 | « Fermer » la correspondance | Hors vigueur, sans bouton pour la fermer de nouveau | Elle ferme la correspondance : elle reste au dictionnaire, hors vigueur, et ne se ferme plus. |
| 7 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La correspondance fermée reste listée.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Le dictionnaire reste ouvert.

## Diapositive 11 — Types de prestataires et règles propres à chacun (critère 8.3)

**Ce que montre la diapositive** : Chaque type de prestataire a ses règles : ce que son portail ouvre, versionné et motivé.

- **Carton-titre** (4 s, README § 4.1) : « 8.3 — Types de prestataires et règles propres à chacun » — profil administration — DEMO-ADM-11.
- **Écran** : menu Administration → `/regles-des-types-de-partenaires` — titre « Règles par type de prestataire ».
- **État de départ** : Dictionnaire des interventions.
- **Reprend** : `OVH-8.3-1` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Règles par type de prestataire » | « Un type que vous n'avez pas réglé n'ouvre rien » | L'administratrice ouvre les règles par type de prestataire : un type non réglé n'ouvre rien. |
| 2 | Choisir « Entreprise d'économie sociale en aide à domicile (EÉSAD) » | Les règles du type | Elle choisit les entreprises d'économie sociale en aide à domicile. |
| 3 | Cocher les quatre fonctions du portail | Les cases cochées une à une | Elle règle les fonctions que leur portail ouvre : recevoir et traiter les orientations, écrire sur un mandat, signaler un écart, déclarer un service. |
| 4 | Cocher les quatre renseignements du dossier | Nom de l'usager, objet, motif, échéance ; rien d'autre | Du dossier, elle n'ouvre que le strict nécessaire : le nom de l'usager, l'objet, le motif et l'échéance de la demande. |
| 5 | Basculer la catégorie de pièces « Enregistrement audio ou vidéo » | La bascule changée | Elle change une catégorie de pièces que l'équipe peut leur ouvrir. |
| 6 | Cocher « Aucune durée maximale » et « Aucun nombre maximal » ; ajouter une plage horaire s'il n'y en a pas | Les conditions d'accès et la plage horaire | Elle fixe les conditions d'accès : ni durée ni nombre maximal, et les heures où le portail est ouvert. |
| 7 | Taper le motif, « Publier la version » | La confirmation : règles publiées | Elle donne le motif du changement, et publie une nouvelle version des règles. |
| 8 | « Voir les versions publiées » | La nouvelle version et son motif | Les versions publiées se consultent : la nouvelle porte son motif. |
| 9 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La nouvelle version porte le motif saisi.
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les règles restent ouvertes ; elles gouvernent le portail que le partenaire ouvrira à l'acte 7.

## Diapositive 12 — Signature, approbation et cosignature (critère 4.8)

**Ce que montre la diapositive** : La cosignature se règle par type de document et par rôle : les PTI exigeront celle du pilotage clinique.

- **Carton-titre** (4 s, README § 4.1) : « 4.8 — Signature, approbation et cosignature » — profil administration — DEMO-ADM-12.
- **Écran** : menu Administration → `/signatures/regles` — titre « Règles de signature ».
- **État de départ** : Règles par type de prestataire.
- **Reprend** : `OVH-4.8-2` (gestes et données déjà éprouvés sur OVH).

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Menu Administration → « Règles de signature » | Les règles en vigueur, par type de document | Le circuit de signatures se configure. L'administratrice ouvre les règles de signature. |
| 2 | Type « Version de plan d'intervention », règle visée « Plan thérapeutique infirmier (PTI) », « Ajouter une étape » : nature « Cosignature », groupe « Pilotage clinique », puis le motif | La règle remplie | Pour les plans thérapeutiques infirmiers, elle exige la cosignature du pilotage clinique. |
| 3 | « Publier la version » | La règle publiée, datée, avec son motif | Elle publie la règle : elle s'appliquera à la prochaine signature d'un PTI. |
| 4 | Défiler l'écran jusqu'en bas, pas à pas, puis remonter au geste suivant | Le bas de la page (pied, pagination, dernières lignes) ; rien ne déborde ni ne se superpose | — (silence ; la voix précédente se termine) |

**Contrôles** :

- La règle publiée est visible avec son motif.
- La règle d'origine est rétablie hors champ après l'acte 6 (`motifDeRetour`).
- Tenue ≥ 1,2 s après chaque enregistrement ; le message de confirmation ou de refus est dans le champ de vision (`toBeInViewport`).
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Les règles de signature restent ouvertes.

## Diapositive 13 — Libellés, listes, règles, formulaires et paramètres configurables sans développement (critère 1.2)

**Ce que montre la diapositive** : Ce que le profil administration ne voit pas : l'adresse d'un autre profil, tapée à la main, est refusée, et l'API refuse d'elle-même.

- **Carton-titre** (4 s, README § 4.1) : « 1.2 — Libellés, listes, règles, formulaires et paramètres configurables sans développement » — profil administration — DEMO-ADM-13.
- **Écran** : `/signatures/regles`.
- **État de départ** : Règles de signature.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse `/taches` (seul `page.goto` permis après la connexion : c'est justement le geste montré) | L'adresse tapée, puis l'accueil, avec la raison du refus | Configurer n'est pas soigner : l'administratrice tente d'ouvrir les tâches de suivi, et l'accès lui est refusé. |
| 2 | Survoler les rubriques du profil | Aucune entrée ne mène à `/taches` | Et rien, dans ses menus, n'y mène. |

**Contrôles** :

- L'adresse finale n'est pas `/taches` ; le titre de l'écran permis est visible.
- Hors champ : `GET /api/taches` et `GET /api/exploitation/etablissements` répondent 403.
- Commun à toutes les diapositives : carton-titre puis titre de l'écran visibles (README § 6.1), tenue ≥ 1,2 s après chaque geste, axe-core sans violation dans l'état final, aucune erreur 5xx, aucune valeur brute (`NaN`, `undefined`).

**Fin et suite** : Menu du compte → « Se déconnecter » : écran de connexion, prêt pour l'agent d'inscription (acte 3).

