# Isolation — démonstration

> Scénario de démonstration filmé de la campagne **US-628**. Méthode, ordre du film et contrôles : [README](README.md).
> Écrit par `outils/ecrire-les-scenarios-du-film.mjs` à partir de sa source unique,
> [`donnees/profil-isolation.json`](donnees/profil-isolation.json) : corriger le JSON, jamais ce fichier.

| | |
|---|---|
| Comptes | exploitation, puis un compte d'administration et une infirmière par établissement (comptes-du-tournage.json) |
| Rôles | `ROLE_TS_SUPER_ADMIN`, `ROLE_TS_ADMINISTRATION`, `ROLE_TS_INTERVENANT`, `ROLE_TS_INSCRIPTION` |
| Surface | Application web, 1280 × 800 |
| Place dans le film | Acte 12 du film : les établissements des lots 1 et 2, étanches l'un à l'autre |

**Préalables, hors champ** :

- Les établissements `SQ-GAS` (Gaspésie, lot 1) et `SQ-BSL` (Bas-Saint-Laurent, lot 2) sont inscrits par l'API, avec leur administration, une infirmière et deux usagers fictifs chacun (`us-628/isolation/preparation.ts`).

**Remise en état** :

- Les deux établissements restent sur la pile de tournage; rien n'est écrit sur le serveur OVH.

## Plan de la présentation

| Diapositive | Exigence | Critère(s) | Écran | Durée cible |
|---:|---|---|---|---:|
| 1 | Isolation logique des données et des accès entre les établissements | 13.9 | `/exploitation` | 0 min 45 s |
| 2 | Isolation logique des données et des accès entre les établissements | 13.9 | `/registre-usagers` | 1 min 00 s |
| 3 | Isolation logique des données et des accès entre les établissements | 13.9 | `/usagers/:identifiant/fiche` | 0 min 25 s |
| 4 | Isolation logique des données et des accès entre les établissements | 13.9 | `/administration` | 0 min 45 s |
| 5 | Isolation logique des données et des accès entre les établissements | 13.9 | `/registre-usagers` | 1 min 00 s |
| 6 | Isolation logique des données et des accès entre les établissements | 13.9 | `/administration` | 0 min 45 s |
| | **Total** | | | **4 min 40 s** |

## Diapositive 1 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : Les deux établissements des lots vivent sur une même plateforme, chacun avec sa propre administration.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-01.
- **Compte** : clé `exploitation`.
- **Écran** : `/exploitation` — titre « Registre des établissements ».
- **État de départ** : Écran de connexion.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `exploitation`, puis menu Administration → « Registre des établissements » | Le registre des établissements | L'exploitant de la plateforme ouvre le registre des établissements. |
| 2 | Pointer la ligne `SQ-GAS`, puis la ligne `SQ-BSL` | Deux établissements actifs, inscrits séparément | La Gaspésie, pour le lot un, et le Bas-Saint-Laurent, pour le lot deux, y sont deux locataires distincts. |
| 3 | « Administrateurs » sur chacune des deux lignes | `admin.gaspesie`, puis `admin.bas-saint-laurent` | Chacun a sa propre administration. Voyons maintenant ce que chaque équipe peut voir de l'autre. |

**Contrôles** :

- Les deux lignes sont visibles; chaque panneau montre le compte de son établissement.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le registre reste à l'écran; l'infirmière de la Gaspésie se connecte ensuite.

## Diapositive 2 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : L'infirmière de la Gaspésie ne voit que les usagers de son établissement; ceux du Bas-Saint-Laurent sont introuvables, par leur nom comme par leur numéro.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-02.
- **Compte** : clé `intervenanteGaspesie`.
- **Écran** : `/registre-usagers` — titre « Registre des usagers ».
- **État de départ** : Écran de connexion, après la déconnexion du compte précédent.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper l'identifiant `inf.arsenault` et le mot de passe de démonstration, « Se connecter » | Le formulaire rempli (mot de passe masqué), puis l'accueil | Une infirmière de la Gaspésie se connecte. |
| 2 | Menu Suivi → « Usagers » | Le registre des usagers | Elle ouvre le registre des usagers. |
| 3 | Pointer chaque ligne du registre | Bernier, Alma et Cloutier, Edna, et personne d'autre | Elle y trouve les personnes suivies par son établissement, et elles seules. |
| 4 | Chercher « Lepage », une personne suivie au Bas-Saint-Laurent | « Aucune fiche ne correspond à cette recherche » | Simone Lepage est suivie au Bas-Saint-Laurent. Cherchée par son nom : aucune fiche. |
| 5 | Chercher la même personne par son numéro d'assurance maladie | « Aucune fiche ne correspond à cette recherche » | Cherchée par son numéro d'assurance maladie : aucune fiche non plus. Rien n'indique même qu'elle existe ailleurs. |

**Contrôles** :

- Aucune ligne ne porte le nom d'un usager du Bas-Saint-Laurent.
- Hors champ : l'API refuse la fiche de l'autre établissement (403 ou 404) et sa recherche par numéro rend zéro résultat.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La recherche vide reste à l'écran.

## Diapositive 3 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : Même l'adresse exacte d'une fiche du Bas-Saint-Laurent n'ouvre rien à la Gaspésie.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-03.
- **Compte** : clé `intervenanteGaspesie`.
- **Écran** : `/usagers/:identifiant/fiche`.
- **État de départ** : Registre de la Gaspésie.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper dans la barre d'adresse celle de la fiche de Simone Lepage, suivie au Bas-Saint-Laurent (seule adresse tapée : c'est le geste montré) | Le refus, sans aucun renseignement de la fiche | Et si elle connaissait l'adresse exacte du dossier ? Le serveur refuse : aucun renseignement ne s'affiche. |

**Contrôles** :

- Le nom de la personne n'apparaît nulle part à l'écran.
- Hors champ : l'API répond 403 ou 404.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : Le refus reste à l'écran.

## Diapositive 4 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : L'administration de la Gaspésie ne gère que ses propres comptes; ceux du Bas-Saint-Laurent lui sont invisibles.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-04.
- **Compte** : clé `administrationGaspesie`.
- **Écran** : `/administration` — titre « Comptes de l'établissement ».
- **État de départ** : Écran de connexion, après la déconnexion du compte précédent.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `admin.gaspesie`, puis menu Administration → « Comptes de l'établissement » | La liste des comptes de l'établissement | L'administration de la Gaspésie se connecte et ouvre la liste de ses comptes. |
| 2 | Pointer chaque compte de la liste | `admin.gaspesie` et `inf.arsenault`; aucun compte du Bas-Saint-Laurent | Elle voit ses utilisateurs, et seulement les siens. Les comptes du Bas-Saint-Laurent n'apparaissent pas : chaque utilisateur appartient à un seul établissement. |

**Contrôles** :

- Aucune ligne ne porte `admin.bas-saint-laurent` ni `inf.pelletier`.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La liste des comptes reste à l'écran.

## Diapositive 5 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : L'infirmière du Bas-Saint-Laurent ne voit que les usagers de son établissement; ceux de la Gaspésie sont introuvables, par leur nom comme par leur numéro.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-05.
- **Compte** : clé `intervenanteBasSaintLaurent`.
- **Écran** : `/registre-usagers` — titre « Registre des usagers ».
- **État de départ** : Écran de connexion, après la déconnexion du compte précédent.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Taper l'identifiant `inf.pelletier` et le mot de passe de démonstration, « Se connecter » | Le formulaire rempli (mot de passe masqué), puis l'accueil | Une infirmière du Bas-Saint-Laurent se connecte. |
| 2 | Menu Suivi → « Usagers » | Le registre des usagers | Elle ouvre le registre des usagers. |
| 3 | Pointer chaque ligne du registre | Lepage, Simone et Ouellet, Annette, et personne d'autre | Elle y trouve les personnes suivies par son établissement, et elles seules. |
| 4 | Chercher « Bernier », une personne suivie en Gaspésie | « Aucune fiche ne correspond à cette recherche » | Alma Bernier est suivie en Gaspésie. Cherchée par son nom : aucune fiche. |
| 5 | Chercher la même personne par son numéro d'assurance maladie | « Aucune fiche ne correspond à cette recherche » | Cherchée par son numéro d'assurance maladie : aucune fiche non plus. Rien n'indique même qu'elle existe ailleurs. |

**Contrôles** :

- Aucune ligne ne porte le nom d'un usager de la Gaspésie.
- Hors champ : l'API refuse la fiche de l'autre établissement (403 ou 404) et sa recherche par numéro rend zéro résultat.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La recherche vide reste à l'écran.

## Diapositive 6 — Isolation logique des données et des accès entre les établissements (critère 13.9)

**Ce que montre la diapositive** : L'administration du Bas-Saint-Laurent ne gère que ses propres comptes; ceux de la Gaspésie lui sont invisibles.

- **Carton-titre** (4 s, README § 4.1) : « 13.9 — Isolation logique des données et des accès entre les établissements » — isolation — DEMO-ISO-06.
- **Compte** : clé `administrationBasSaintLaurent`.
- **Écran** : `/administration` — titre « Comptes de l'établissement ».
- **État de départ** : Écran de connexion, après la déconnexion du compte précédent.

| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
|---:|---|---|---|
| 1 | Se connecter avec `admin.bas-saint-laurent`, puis menu Administration → « Comptes de l'établissement » | La liste des comptes de l'établissement | L'administration du Bas-Saint-Laurent se connecte et ouvre la liste de ses comptes. |
| 2 | Pointer chaque compte de la liste | `admin.bas-saint-laurent` et `inf.pelletier`; aucun compte de la Gaspésie | Elle voit ses utilisateurs, et seulement les siens. Les comptes de la Gaspésie n'apparaissent pas : chaque utilisateur appartient à un seul établissement. |

**Contrôles** :

- Aucune ligne ne porte `admin.gaspesie` ni `inf.arsenault`.
- Commun à toutes les diapositives : README § 6.1.

**Fin et suite** : La liste des comptes reste à l'écran.
