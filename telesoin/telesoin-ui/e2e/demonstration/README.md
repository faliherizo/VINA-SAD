# Démonstration filmée par profil — campagne finale US-628

> Scénarios de la campagne e2e filmée et commentée **US-628** (la dernière story, tournée après toutes les autres),
> écrits **par profil utilisateur** et **comme une présentation** : chaque fichier `profil-*.md` est un jeu de
> diapositives, une diapositive par exigence montrée. Les données et la narration sont en JSON à côté
> (`donnees/profil-*.json`). Les specs filmés qui les jouent sont dans `us-628/`, un acte par profil (voir « Tourner » ci-dessous).
>
> **Tourner.** Le film se tourne sur la pile locale de tournage, qui exécute la composition du serveur OVH ; le
> serveur est ensuite seulement validé (ADR-0272). Depuis `telesoin/` : `deploiement/pile-de-tournage.sh monter
> <.env.livraison>` ; puis depuis `telesoin-ui/` : `npm run film:repeter` (sans vidéo), `npm run film:tourner`,
> `npm run film:monter`. `FILM_DIAPOSITIVES=DEMO-INT-15,…` retourne ces seules diapositives ; `FILM_SANS_SUFFIXE=1`
> n'ajoute aucun code d'exécution aux textes saisis, sur une base neuve seulement. Les visites du jour et la tournée
> mobile dépendent de l'heure : tourner entre 15 h 15 et minuit.
>
> Les anciens fichiers de ce dossier (`01-profils.spec.ts` à `11-exploitation.spec.ts`, `film.ts`, `assembler.mjs`)
> sont le film de démonstration de la pile locale (projet Playwright `demonstration`) ; ils ne sont pas touchés.

## 1. Ce qui est demandé (2026-12-14)

1. Un scénario de démonstration **par profil utilisateur**, au regard des exigences fonctionnelles : le profil se
   connecte, voit son tableau de bord, **ajoute** (on montre bien comment), **modifie**, **assigne**, retire ou
   ferme… et de même pour chaque fonctionnalité.
2. D'un écran à l'autre, la démonstration **continue dans l'application**, avec le **titre de l'exigence** présentée ;
   elle **ne revient pas à la page d'accueil de la vitrine**.
3. Les scénarios s'écrivent en `.md`, **un titre par présentation**, comme on présente un projet en diapositives ;
   une exigence qui concerne plusieurs profils est montrée aussi dans les autres.
4. L'écran présenté est **visible** dans la vidéo, chaque page testée est **descendue jusqu'en bas**, et **rien n'est
   accéléré**.
5. Exigence permanente : vidéos tirées de **vrais e2e** (pile locale depuis le 2026-12-15, OVH validé ensuite),
   voix française synchronisée geste par geste, **au moins 50 minutes** au total, chaque fonctionnalité montrée en
   détail (créer, modifier, retirer, assigner, listes).

## 2. Méthode

### 2.1 Un fichier par profil, une diapositive par exigence

Chaque `profil-*.md` commence par la carte du profil (compte, rôles du domaine, source, surface, place dans le film,
écrans ouverts, préalables et remise en état), puis le **plan de la présentation**, puis les diapositives :

```
## Diapositive N — <Titre de l'exigence> (critère x.y)
Ce que montre la diapositive · Carton-titre · Écran (menu → route — titre h1) · État de départ · Reprend (cas OVH)
| # | Geste | Ce que l'on doit voir | Narration (voix « Amélie ») |
Contrôles · Fin et suite
```

- **Carton-titre** : la diapositive s'ouvre sur un carton plein écran « x.y — Titre de l'exigence », le profil et
  l'identifiant `DEMO-…` (§ 4.1).
- **Gestes** : un geste par ligne, dans l'ordre où le spec les fait. Le CRUD est montré en entier là où il existe :
  ouvrir le formulaire → le remplir **champ par champ** (frappe visible) → montrer le refus quand une règle l'exige
  (motif, doublon, borne) → enregistrer → **modifier** → **assigner** (rechercher, puis choisir) → **retirer,
  désactiver, annuler ou fermer** (rien ne se supprime de ce qui fait trace : c'est l'historique qui le garde).
- **Ce que l'on doit voir** : l'état de l'écran que la vidéo doit montrer après le geste — c'est ce que vérifie le
  contrôle de visibilité (§ 4.1).
- **Narration** : la phrase que dit la voix, au moment du geste (`dire('cle')` puis le geste, comme
  `e2e/ovh/librairie/narration.ts`). La dernière ligne de chaque tableau est le **défilement jusqu'en bas** de la
  page, sans voix.
- **Fin et suite** : l'état laissé à l'écran ; la diapositive suivante en part **par la navigation de l'application**
  (menu, onglet du dossier, fil d'Ariane, bouton), jamais par la vitrine ni par une adresse tapée — la seule adresse
  tapée après la connexion est celle que montre une diapositive de refus.

**Jamais de passage à l'anglais dans le film** (consigne du 2026-12-14) : les contenus de la base de
démonstration sont en français ; une interface en anglais autour de données en français donnerait une
image incohérente. Le critère 1.1 se montre en français seulement.

### 2.2 Données et narration en JSON, source unique

`donnees/profil-*.json` porte **tout** le scénario : pour chaque diapositive, ses critères, son écran, son état de
départ, ses gestes (`cle`, `geste`, `voir`, `narration`), ses contrôles, sa suite et ses données saisies. Le
fichier `.md` en est la présentation lisible ; le spec lit le JSON (la clé `cle` est celle de `dire()`), et un
essai d'US-628 vérifie que les deux disent la même chose. Les règles des données sont celles de la campagne OVH
(`e2e/ovh/campagne-ovh.md`) :

- **jeu de démonstration OVH** : usagère Sophie Boucher (`33333333-3333-4333-8333-333333333333`), usagère du portail
  Louise Tremblay, collègue Marie Côté (`inf.cote`), équipes « Soutien à domicile — secteur Nord » et « … — Rimouski
  (démonstration des routes) », adresses publiques de Rimouski (OpenStreetMap) ; personnes fictives, **marque VINA**
  seulement (partenaire « VINA Aide à domicile ») ;
- **suffixe d'exécution** (`OVH_EXECUTION`) ajouté par le spec à tout texte saisi : une exécution ne heurte jamais
  une autre ;
- **aucun secret** : les identifiants viennent de `e2e/ovh/donnees/comptes-ovh.json` (clé `compte` de chaque profil),
  le mot de passe de démonstration est lu là et n'est recopié nulle part ; aucun secret TOTP n'est écrit ;
- **rien de perdu** : ce qui est ajouté à la fiche de démonstration est retiré dans la diapositive même ; les
  paramètres touchés reviennent à leur valeur ; un dossier clinique, lui, ne s'efface pas (notes, plans, services
  rendus restent, suffixés).

### 2.3 Un contexte par profil, une navigation continue

Le spec d'US-628 ouvre **un contexte de navigateur par profil** (ou par partie de profil), enregistré d'un seul
tenant (`browser.newContext({ recordVideo })`, suite `serial`), et y enchaîne les diapositives : la connexion se fait
**une fois**, par l'écran réel de connexion de l'application, et chaque diapositive part de l'écran laissé par la
précédente. Le passage d'un profil au suivant se fait par **menu du compte → « Se déconnecter »**, qui mène à
`/connexion` (`coquille/panneau-du-compte.ts`), jamais à la vitrine (`/`).

## 3. Les profils

Les profils sont ceux du domaine (`telesoin-domain/…/partage/Role.java`, onze rôles), tels que les comptes de
démonstration les portent (Liquibase, contexte de démonstration : `022-comptes-de-demonstration.sql`,
`028-registre-des-etablissements.sql`, `246-compte-partenaire-de-demonstration.sql`) et que le plan de navigation
les sert (`telesoin-ui/src/app/noyau/plan-de-navigation.ts`, écrans vérifiés par `e2e/ovh/donnees/acces-par-profil.json`).

| Fichier | Compte (`comptes-ovh.json`) | Rôles du domaine | Surface | Diapositives | Durée cible |
|---|---|---|---|---:|---:|
| [profil-superadmin.md](profil-superadmin.md) | `exploitation` (`exploitation`) | `ROLE_TS_SUPER_ADMIN` | Application web, 1280 × 800 | 4 | 3 min 25 s |
| [profil-administration.md](profil-administration.md) | `admin.capitale` (`administration`) | `ROLE_TS_ADMINISTRATION` | Application web, 1280 × 800 | 13 | 13 min 55 s |
| [profil-accueil-et-inscription.md](profil-accueil-et-inscription.md) | `agent.inscription` (`inscription`) | `ROLE_TS_INSCRIPTION` | Application web, 1280 × 800 | 9 | 8 min 05 s |
| [profil-pilotage-clinique.md](profil-pilotage-clinique.md) | `dr.gagnon` (`pilote`) | `ROLE_TS_PILOTAGE`, `ROLE_TS_EXTRACTION` | Application web, 1280 × 800 | 36 | 39 min 10 s |
| [profil-intervenante.md](profil-intervenante.md) | `inf.tremblay` (`intervenante`) | `ROLE_TS_INTERVENANT`, `ROLE_TS_INSCRIPTION` | web, puis mobile | 49 | 50 min 40 s |
| [profil-partenaire.md](profil-partenaire.md) | `partenaire.demonstration` (`partenaire`) | `ROLE_TS_PARTENAIRE` | Application web, 1280 × 800 — portail partenaire | 5 | 4 min 30 s |
| [profil-usager.md](profil-usager.md) | `louise.tremblay` (`usagere`) | `ROLE_TS_USAGER` | web, puis mobile | 9 | 6 min 45 s |
| [profil-proche-aidant.md](profil-proche-aidant.md) | `proche.demonstration` (`proche`) | `ROLE_TS_PROCHE` | Application web, 1280 × 800 | 4 | 3 min 15 s |
| [profil-milieu-de-vie.md](profil-milieu-de-vie.md) | `rpa.demonstration` (`milieuDeVie`) | `ROLE_TS_MILIEU_VIE` | Application web, 1280 × 800 | 3 | 2 min 15 s |
| [profil-parc.md](profil-parc.md) | `magasin.capitale` (`magasinier`) | `ROLE_TS_PARC` | Application web, 1280 × 800 | 3 | 2 min 10 s |
| [profil-isolation.md](profil-isolation.md) | `exploitation`, puis quatre comptes ouverts par le tournage (`comptes-du-tournage.json`) | `ROLE_TS_SUPER_ADMIN`, `ROLE_TS_ADMINISTRATION`, `ROLE_TS_INTERVENANT` | Application web, 1280 × 800 | 6 | 4 min 40 s |
| [profil-systemes-externes.md](profil-systemes-externes.md) | `dr.gagnon`, `inf.tremblay`, `admin.capitale` | `ROLE_TS_PILOTAGE`, `ROLE_TS_INTERVENANT`, `ROLE_TS_ADMINISTRATION` | Application web, 1280 × 800 | 14 | 16 min 05 s |
| **Total** | | | | **155** | **2 h 43 min** |

Le rôle `ROLE_TS_EXTRACTION` n'a pas de compte à lui seul : il est porté par `dr.gagnon` avec le pilotage, et ses
écrans (rapports, extraction, dictionnaires) sont montrés dans le profil pilotage clinique. `inf.tremblay` porte aussi
`ROLE_TS_INSCRIPTION`. Aucun rôle n'est inventé.

## 4. L'ordre du film

Le film suit les profils, mais respecte ce que l'un prépare pour l'autre : l'administration règle ce que le
partenaire verra et ce que la signature exigera, le pilote inscrit le partenaire, publie le questionnaire et donne sa
journée à l'intervenante, l'intervenante signe, corrige et oriente, puis le pilote cosigne, approuve et analyse, et le
partenaire accepte ce qui lui a été orienté. Rien de ce qui est montré n'est préparé par l'API quand un profil
précédent peut le faire à l'écran ; les seuls préalables hors champ sont listés dans chaque fichier.

| Acte | Profil | Ce qu'il montre | Diapositives | Durée cible | Transition vers l'acte suivant |
|---:|---|---|---|---:|---|
| 1 | [superadmin](profil-superadmin.md) | la plateforme unique, ses établissements et ses modules | `DEMO-SUP-01` → `DEMO-SUP-04` (4) | 3 min 25 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 2 | [administration](profil-administration.md) | l'établissement se configure, sans développement | `DEMO-ADM-01` → `DEMO-ADM-13` (13) | 13 min 55 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 3 | [accueil-et-inscription](profil-accueil-et-inscription.md) | une personne entre au registre, et sa demande dans la file | `DEMO-INS-01` → `DEMO-INS-09` (9) | 8 min 05 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 4 | [pilotage-clinique](profil-pilotage-clinique.md) | le pilote prépare (partenaire, outils cliniques, planification, routes) | `DEMO-PIL-01` → `DEMO-PIL-15` (15) | 18 min 10 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 5 | [intervenante](profil-intervenante.md) | la journée de l'intervenante, du tableau de bord au service rendu, puis sur le téléphone | `DEMO-INT-01` → `DEMO-INT-48`, dont `DEMO-INT-36B` (49) | 50 min 40 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 6 | [pilotage-clinique](profil-pilotage-clinique.md) | le pilote supervise ce que l'intervenante vient de faire, puis analyse | `DEMO-PIL-16` → `DEMO-PIL-36` (21) | 21 min 00 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 7 | [partenaire](profil-partenaire.md) | le partenaire reçoit, accepte, confirme et signale | `DEMO-PAR-01` → `DEMO-PAR-05` (5) | 4 min 30 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 8 | [usager](profil-usager.md) | la personne suivie, chez elle | `DEMO-USA-01` → `DEMO-USA-09` (9) | 6 min 45 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 9 | [proche-aidant](profil-proche-aidant.md) | le proche, dans la limite de ce qui est consenti | `DEMO-PRO-01` → `DEMO-PRO-04` (4) | 3 min 15 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 10 | [milieu-de-vie](profil-milieu-de-vie.md) | la résidence, dans la limite de ce que chaque résident consent | `DEMO-MDV-01` → `DEMO-MDV-03` (3) | 2 min 15 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 11 | [parc](profil-parc.md) | la logistique, sans aucune donnée de santé | `DEMO-PRC-01` → `DEMO-PRC-03` (3) | 2 min 10 s | menu du compte → « Se déconnecter » → `/connexion` → connexion du profil suivant |
| 12 | [isolation](profil-isolation.md) | les établissements des lots 1 et 2, étanches l'un à l'autre (critère 13.9) | `DEMO-ISO-01` → `DEMO-ISO-06` (6) | 4 min 40 s | chaque établissement se connecte à son tour |
| 13 | [systèmes externes](profil-systemes-externes.md) | chaque dépendance externe simulée, des deux côtés de la liaison, et la signature par VinaSign (§ 4.2) | `DEMO-EXT-01` → `DEMO-EXT-14` (14) | 16 min 05 s | le film passe au téléphone |
| 14 | [application installée](profil-application-installee.md) | l'application mobile installée sur un téléphone Android, entre les mains de l'infirmière, de l'usagère et du proche (§ 4.3) | `DEMO-APP-01` → `DEMO-APP-11` (11) | 9 min 10 s | fin du film (carton « Fin de la démonstration ») |
| | | | | **2 h 43 min** | |

La durée cible compte le carton-titre (4 s), les tenues après chaque geste et le défilement jusqu'en bas ; le film complet dépasse largement le minimum de 50 minutes. La partie mobile de l'intervenante (diapositives 44 à 48) et celle de l'usagère (6 à 9) se tournent dans un contexte à la taille d'un téléphone (360 × 800), dans le même acte.

### 4.1 Le carton-titre

Chaque diapositive commence par un carton plein écran, **dans le navigateur** (donc filmé à vitesse réelle, sans
montage) : une couche `<div role="status">` injectée par le spec, au-dessus de l'écran courant, qui porte
« x.y — Titre de l'exigence », le profil et l'identifiant `DEMO-…`, sur un fond de la marque VINA qui porte un
**repère de synchronisation** (carré de 32 × 32 px en haut à gauche, couleur pleine réservée à ce seul usage). Il
reste **4 s**, puis disparaît sans rechargement : l'écran courant réapparaît tel quel, et la diapositive continue.
Le texte du carton est celui du JSON (`criteres`, `titre`) ; contraste ≥ 4,5:1 calculé ; il n'est pas un sous-titre
(la description écrite reste à côté de la vidéo sur la vitrine, WCAG 1.2.1).

> Décision à consigner par un ADR au moment d'écrire le spec : ADR-0147 et ADR-0201 excluent tout texte incrusté ; la
> demande du 2026-12-14 (un titre par présentation) l'amende pour les cartons-titres seulement.

### 4.2 Les systèmes externes simulés (acte 13)

Trois temps par diapositive : le schéma de la connexion (qui appelle qui, par quel protocole, ce qui change en
production), le geste dans Télésoin, puis le **journal du système simulé**, lu à l'instant par son API. Ces systèmes
n'ont pas d'interface : `us-628/systemes/console.ts` rend leur journal dans une page qui dit partout « simulé ». Un
journal vide fait échouer la diapositive : le film n'affirme aucun échange qui n'a pas eu lieu. On passe à cette page
par son adresse, jamais par un menu de Télésoin, puisqu'elle n'en fait pas partie.

Hors du film : les objets connectés (retirés du périmètre, question Q14).

### 4.3 L'application installée (acte 14)

Les diapositives mobiles des actes 5 et 8 montrent l'application à la taille d'un téléphone, dans un navigateur.
L'acte 14 montre l'**application Android installée** (APK), sur un téléphone simulé : `us-628/moteur/appareil.ts` la
touche à travers l'arbre d'accessibilité, et `screenrecord` enregistre son écran à vitesse réelle. Une prise
par diapositive (`tournage-appareil.ts`), de même forme que celles du navigateur : le montage ne les distingue pas.

```bash
# dans telesoin-mobile, l'APK relié à la pile de tournage (« adb reverse » fait le pont)
export EXPO_PUBLIC_RACINE_API=http://localhost:14400 EXPO_PUBLIC_FOND_DE_CARTE=/tuiles/rimouski.pmtiles
npx expo export:embed --platform android --dev false --entry-file index.ts \
  --bundle-output android/app/src/main/assets/index.android.bundle --assets-dest android/app/src/main/res
(cd android && ./gradlew app:assembleDebug -PreactNativeArchitectures=x86_64)
adb install -r android/app/build/outputs/apk/debug/app-debug.apk
# une fois par téléphone simulé : le lecteur d'écran d'Appium (il reste en marche, « uiautomator dump » est trop lent)
npm pack appium-uiautomator2-server@11.7.12 && tar xzf appium-uiautomator2-server-*.tgz
for apk in package/apks/*.apk; do adb install -r -g "$apk"; done
# dans telesoin-ui, l'émulateur démarré
npm run film:tourner -- e2e/demonstration/us-628/14
```

Les textes saisis s'écrivent sans accent : le clavier piloté par `adb` n'en produit pas.

## 5. Couverture des 70 critères fonctionnels

Chaque critère des sections 1 à 12 (grille de l'addenda no 3, matrice
`docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md`) est montré **au moins une fois**, dans son profil
le plus naturel (colonne « Profil principal »), et **aussi dans les autres profils** qu'il concerne. Notation :
`profil D-n` = diapositive n du fichier du profil. Tableau produit à partir des JSON (aucun critère oublié : un
critère sans diapositive ferait échouer l'essai de cohérence d'US-628).

| Critère | Exigence | Profil principal → diapositive(s) | Aussi montré dans |
|---|---|---|---|
| 1.1 | Solution et documentation en français | [intervenante](profil-intervenante.md) D-1, D-2, D-3, D-44 | [super-administration](profil-superadmin.md) D-1 ; [administration](profil-administration.md) D-1 ; [accueil et inscription](profil-accueil-et-inscription.md) D-1 ; [pilotage clinique](profil-pilotage-clinique.md) D-1 ; [partenaire](profil-partenaire.md) D-1 ; [usager](profil-usager.md) D-1, D-2, D-6 ; [proche aidant](profil-proche-aidant.md) D-1 ; [milieu de vie](profil-milieu-de-vie.md) D-1 ; [parc](profil-parc.md) D-1 |
| 1.2 | Libellés, listes, règles, formulaires et paramètres configurables sans développement | [administration](profil-administration.md) D-2, D-3, D-4, D-5, D-8, D-13 | [pilotage clinique](profil-pilotage-clinique.md) D-36 ; [intervenante](profil-intervenante.md) D-43 |
| 1.3 | Paramètres distincts par territoire ou unité administrative | [administration](profil-administration.md) D-6, D-7 | — |
| 2.1 | File de travail filtrable des demandes | [accueil et inscription](profil-accueil-et-inscription.md) D-5, D-7 | [intervenante](profil-intervenante.md) D-4, D-5 ; [usager](profil-usager.md) D-5 |
| 2.2 | Prioriser, assigner, réassigner, suspendre, refuser, fermer et rouvrir une demande avec motif | [intervenante](profil-intervenante.md) D-6, D-7, D-8, D-9 | — |
| 2.3 | Délais entre réception, assignation, première intervention et prise en charge | [pilotage clinique](profil-pilotage-clinique.md) D-27 | [intervenante](profil-intervenante.md) D-10 |
| 2.4 | Orientation d'une demande vers une équipe ou un partenaire, et son suivi | [intervenante](profil-intervenante.md) D-11, D-12, D-14 | — |
| 2.5 | Listes d'attente par service | [accueil et inscription](profil-accueil-et-inscription.md) D-6 | [pilotage clinique](profil-pilotage-clinique.md) D-26 ; [intervenante](profil-intervenante.md) D-13 |
| 2.6 | Transmission à I-CLSC | [pilotage clinique](profil-pilotage-clinique.md) D-33 | [systèmes externes](profil-systemes-externes.md) D-1, D-2 |
| 2.7 | Continuité des suivis lors d'un changement d'intervenant | [pilotage clinique](profil-pilotage-clinique.md) D-20, D-21 | — |
| 3.1 | Création ou rapprochement du dossier, prévention des doublons | [accueil et inscription](profil-accueil-et-inscription.md) D-3, D-4, D-8, D-9 | — |
| 3.2 | Fiche usager complète | [intervenante](profil-intervenante.md) D-15, D-16, D-17, D-19 | [usager](profil-usager.md) D-8 |
| 3.3 | Recherche d'usager multicritère | [accueil et inscription](profil-accueil-et-inscription.md) D-2 | [pilotage clinique](profil-pilotage-clinique.md) D-30 |
| 3.4 | Historique des modifications du dossier | [intervenante](profil-intervenante.md) D-17, D-18 | — |
| 3.5 | Consignes pour une prestation sécuritaire | [intervenante](profil-intervenante.md) D-20 | — |
| 3.6 | Chronologie des notes, filtrable | [intervenante](profil-intervenante.md) D-21 | — |
| 3.7 | Documents et médias joints au dossier | [intervenante](profil-intervenante.md) D-22 | [systèmes externes](profil-systemes-externes.md) D-14 |
| 3.8 | Export complet du dossier | [pilotage clinique](profil-pilotage-clinique.md) D-31 | — |
| 4.1 | Documentation selon le rôle et le champ d'exercice | [intervenante](profil-intervenante.md) D-23 | — |
| 4.2 | Plans du SAD produits et suivis | [intervenante](profil-intervenante.md) D-29 | — |
| 4.3 | Formulaires configurables avec validations | [pilotage clinique](profil-pilotage-clinique.md) D-3 | [intervenante](profil-intervenante.md) D-28 |
| 4.4 | Préremplissage avec provenance | [intervenante](profil-intervenante.md) D-27 | — |
| 4.5 | Saisie progressive et brouillons | [intervenante](profil-intervenante.md) D-24, D-45 | — |
| 4.6 | Notes tardives et addendas sans masquer l'original | [intervenante](profil-intervenante.md) D-25, D-26 | — |
| 4.7 | Correction associée à son auteur, sa date et son motif | [intervenante](profil-intervenante.md) D-26 | — |
| 4.8 | Signature, approbation et cosignature | [administration](profil-administration.md) D-12 | [pilotage clinique](profil-pilotage-clinique.md) D-16 ; [intervenante](profil-intervenante.md) D-31 ; [systèmes externes](profil-systemes-externes.md) D-8, D-9 |
| 4.9 | Outils configurables selon la profession, le service et le contexte | [pilotage clinique](profil-pilotage-clinique.md) D-5, D-35 | [intervenante](profil-intervenante.md) D-30 |
| 4.10 | Cycle de vie des outils cliniques | [pilotage clinique](profil-pilotage-clinique.md) D-4 | — |
| 4.11 | Évolution des plans dans le temps | [intervenante](profil-intervenante.md) D-32 | — |
| 5.1 | Horaires, disponibilités et absences | [pilotage clinique](profil-pilotage-clinique.md) D-6 | [intervenante](profil-intervenante.md) D-34 |
| 5.2 | Planification d'interventions uniques ou récurrentes | [pilotage clinique](profil-pilotage-clinique.md) D-7, D-8 | — |
| 5.3 | Conflits d'horaire et assignations incompatibles signalés | [pilotage clinique](profil-pilotage-clinique.md) D-9 | — |
| 5.4 | Changements de situation venant des systèmes sources | [pilotage clinique](profil-pilotage-clinique.md) D-34 | [systèmes externes](profil-systemes-externes.md) D-4 |
| 5.5 | Transfert ou réassignation d'une intervention avec traçabilité | [pilotage clinique](profil-pilotage-clinique.md) D-20 | — |
| 5.6 | Suivi des interventions par état | [pilotage clinique](profil-pilotage-clinique.md) D-23 | — |
| 5.7 | Tâche ponctuelle avec échéance et réalisation | [intervenante](profil-intervenante.md) D-33 | — |
| 5.8 | Agenda unique des visites, appels et rencontres | [pilotage clinique](profil-pilotage-clinique.md) D-10 | [intervenante](profil-intervenante.md) D-35 |
| 5.9 | Charge de travail de l'équipe et de chaque intervenant | [pilotage clinique](profil-pilotage-clinique.md) D-24 | — |
| 5.10 | Charges de cas par programme et territoire | [pilotage clinique](profil-pilotage-clinique.md) D-25 | — |
| 5.11 | Suspendre, annuler, reporter ou reprendre les services | [pilotage clinique](profil-pilotage-clinique.md) D-22 | — |
| 5.12 | Transfert en bloc d'une charge de cas | [pilotage clinique](profil-pilotage-clinique.md) D-21 | — |
| 6.1 | Génération et optimisation des routes | [pilotage clinique](profil-pilotage-clinique.md) D-11 | — |
| 6.2 | Modifier, verrouiller et relancer une route | [pilotage clinique](profil-pilotage-clinique.md) D-13 | — |
| 6.3 | Routes sur une carte : séquence, distances et temps | [pilotage clinique](profil-pilotage-clinique.md) D-12 | [systèmes externes](profil-systemes-externes.md) D-13 |
| 6.4 | Horaire, route et renseignements transmis à l'intervenant | [intervenante](profil-intervenante.md) D-36, D-44 | — |
| 6.5 | Réaffectation rapide d'une route | [pilotage clinique](profil-pilotage-clinique.md) D-15; [intervenante](profil-intervenante.md) D-36 bis (l'avis par la cloche, ADR-0268) | [systèmes externes](profil-systemes-externes.md) D-12 |
| 6.6 | Route planifiée, route exécutée et motifs d'écart | [pilotage clinique](profil-pilotage-clinique.md) D-19 | — |
| 6.7 | Interventions impossibles, non assignées ou en chevauchement signalées | [pilotage clinique](profil-pilotage-clinique.md) D-14 | — |
| 6.8 | Mode hors ligne sécurisé | [intervenante](profil-intervenante.md) D-47 | — |
| 6.9 | Synchronisation automatique au retour du réseau | [intervenante](profil-intervenante.md) D-48 | — |
| 7.1 | Confirmation du service rendu | [intervenante](profil-intervenante.md) D-37, D-46 | — |
| 7.2 | États de réalisation distingués | [intervenante](profil-intervenante.md) D-38 | — |
| 7.3 | Justification d'un service non entièrement réalisé | [intervenante](profil-intervenante.md) D-39 | — |
| 7.4 | Rapprochement autorisé, planifié, rendu et facturé | [pilotage clinique](profil-pilotage-clinique.md) D-17 | — |
| 7.5 | Correction d'un service rendu journalisée et approuvée | [intervenante](profil-intervenante.md) D-40 | [pilotage clinique](profil-pilotage-clinique.md) D-17 |
| 7.6 | Plusieurs mécanismes de confirmation selon le profil | [pilotage clinique](profil-pilotage-clinique.md) D-18 | [intervenante](profil-intervenante.md) D-37 ; [partenaire](profil-partenaire.md) D-4 ; [systèmes externes](profil-systemes-externes.md) D-10 |
| 8.1 | Répertoire des partenaires | [pilotage clinique](profil-pilotage-clinique.md) D-2 | — |
| 8.2 | Portail partenaire sécurisé | [partenaire](profil-partenaire.md) D-3, D-5 | — |
| 8.3 | Types de prestataires et règles propres à chacun | [administration](profil-administration.md) D-11 | [partenaire](profil-partenaire.md) D-5 |
| 8.4 | Échanges bidirectionnels avec les partenaires | [intervenante](profil-intervenante.md) D-14 | [partenaire](profil-partenaire.md) D-3 |
| 8.5 | Confirmation des services et signalement d'écarts par le partenaire | [partenaire](profil-partenaire.md) D-4 | — |
| 8.6 | Notifications aux partenaires | [partenaire](profil-partenaire.md) D-2 | — |
| 9.1 | Concordance des services facturés | [pilotage clinique](profil-pilotage-clinique.md) D-32 | — |
| 10.1 | Communications protégées, limitées aux destinataires autorisés | [usager](profil-usager.md) D-3, D-4, D-5, D-7, D-9 | [intervenante](profil-intervenante.md) D-41, D-42 ; [proche aidant](profil-proche-aidant.md) D-2, D-3, D-4 ; [milieu de vie](profil-milieu-de-vie.md) D-2, D-3 ; [systèmes externes](profil-systemes-externes.md) D-11 |
| 11.1 | Extraction de rapports | [pilotage clinique](profil-pilotage-clinique.md) D-27 | — |
| 11.2 | Filtrer, trier, enregistrer des vues et voir le détail | [pilotage clinique](profil-pilotage-clinique.md) D-28 | — |
| 11.3 | Dictionnaire de données et exploitation autonome | [pilotage clinique](profil-pilotage-clinique.md) D-29 | — |
| 11.4 | Dictionnaire configurable des interventions et services | [administration](profil-administration.md) D-10 | — |
| 12.1 | Intégration progressive des professions, programmes et territoires | [super-administration](profil-superadmin.md) D-2, D-3, D-4 | [administration](profil-administration.md) D-8 ; [parc](profil-parc.md) D-2, D-3 |
| 12.2 | Évolution du modèle sans compromettre l'historique | [administration](profil-administration.md) D-9 | — |

**70/70 critères montrés** ; 18 le sont dans plusieurs profils.

Dépendances externes montrées dans leur **état réel**, sans rien simuler (règle 6 de la campagne OVH) : 2.6 (I-CLSC,
⛔ E-02), 5.4 (flux ADT, ⛔ E-03), 3.1 (index patient régional, ⛔ E-01, file des doublons). La cartographie (6.1 à
6.7) est celle, auto-hébergée, de la démonstration OVH ; si elle est éteinte, les diapositives des routes ne sont pas
tournées et le spec le dit.

## 6. Contrôles automatiques de la vidéo

Le spec d'US-628 et le montage vérifient eux-mêmes ce que l'on exige du film ; une vidéo qui ne les passe pas n'est
pas montée. Ces contrôles s'ajoutent à ceux de la campagne OVH (axe-core dans l'état final, aucune réponse 5xx,
aucune valeur brute) et à ceux de mise en page (aucun débordement, aucun recouvrement, cibles ≥ 24 px, ≥ 44 px pour
l'usager, le proche et le mobile).

### 6.1 L'écran présenté est visible

Pendant l'essai, chaque événement est horodaté dans un **journal de tournage** (`e2e/resultats/demonstration/journal.jsonl`,
jamais versionné) : début et fin du carton-titre, titre de l'écran visible, chaque phrase (`dire`), chaque geste,
chaque défilement, chaque adresse.

| Contrôle | Règle | Où |
|---|---|---|
| Carton-titre | visible ≥ 4 s (`toBeVisible` à l'entrée et à la sortie, écart mesuré) | spec |
| Titre de l'écran | le `h1` attendu (`ecran.titre` du JSON) est **dans le champ de vision** (`toBeInViewport`) pendant ≥ 4 s après le carton, avant le premier geste | spec |
| Élément du geste | `toBeInViewport()` **avant** le geste (défilement doux jusqu'à lui s'il le faut) et **après** pour ce qu'il montre (`voir`) | spec, aide `geste()` |
| Tenue après chaque geste | ≥ 1 200 ms entre la fin du geste (réponse réseau comprise) et le geste suivant ; ≥ 2 000 ms sur le résultat final | journal |
| Frappe visible | tout texte saisi d'une démonstration de formulaire est tapé (`pressSequentially`, 40 à 60 ms par caractère), jamais posé d'un coup (`fill`) ; `fill` reste permis pour les préalables hors champ | lint du spec |
| Pointeur visible | un pointeur dessiné (couche injectée par `addInitScript`) se déplace jusqu'à la cible (`mouse.move` en 15 pas) avant chaque clic | spec |
| Bas de page | après le dernier geste de la diapositive, `main` défile **pas à pas** (molette, 240 px toutes les 150 ms) jusqu'à `scrollTop + clientHeight ≥ scrollHeight − 2`, tenue 1,5 s, puis remonte ; durée de la descente ≥ 1,5 s quand la page déborde | spec, journal |
| Aucune vitrine | après la première connexion, aucune adresse du journal n'est `/` ni `/connexion` hors d'une déconnexion voulue | journal |
| Aucun saut d'adresse | `page.goto` interdit après la connexion, sauf dans une diapositive de refus (`REFUS`) | lint du spec |
| Image | après montage, le repère du carton est détecté dans la vidéo (filtre `crop` + `signalstats` de ffmpeg) à l'instant prévu par le journal, ± 0,2 s, et pendant ≥ 100 images (4 s à 25 i/s) | montage |

### 6.2 Rien n'est accéléré

| Contrôle | Règle | Où |
|---|---|---|
| Chaîne de montage | aucun filtre ni option qui change la vitesse : `setpts`, `atempo`, `asetrate`, `-itsscale`, `framestep`, `select=`, `minterpolate`, `speed` ; le test du montage (`outils/videos-ovh/montage.test.mjs`) refuse une liste d'arguments ffmpeg qui en contient | essai Node |
| Cadence brute | dans la vidéo brute de Playwright, toutes les images sont espacées de 40 ms (`ffprobe -show_entries frame=pts_time`) et `nb_images / 25 = durée` à ± 0,1 s | montage |
| Durée murale | pour chaque diapositive, durée dans la vidéo (entre deux repères de carton) = durée murale du journal, à ± max(0,5 s ; 1 %) | montage |
| Synchronisation voix | chaque phrase est posée à l'instant du journal **mesuré depuis le repère du carton** (et non depuis l'ouverture de la page) ; écart ≤ 0,3 s | montage |
| Prolongation | si la voix dépasse l'image, la dernière image est tenue (`tpad`), jamais l'image accélérée ni la voix comprimée ; une prolongation > 2 s fait échouer le montage : c'est la tenue du spec qu'il faut allonger | montage |
| Film | `avg_frame_rate = r_frame_rate = 25/1` ; durée du film = somme des diapositives ± 1 s ; piste son et piste image de même durée ± 0,2 s ; durée ≥ 50 min | montage |
| `slowMo` | absent de la configuration (le rythme vient des tenues explicites, mesurées, non d'un ralenti global) | essai de configuration |

## 7. Diagnostic des vidéos actuelles (campagne OVH du 2026-12-10, 98 cas, film de 1 h 29 min)

Mesuré sur les vidéos de la dernière campagne (`e2e/resultats/ovh/cas/*.webm`, `src/assets/videos-ovh/`), en
lecture seule.

**Aucune accélération dans le montage ni dans l'enregistrement.**

- Aucun `setpts`, `atempo`, `-itsscale` ni `speed` dans tout `telesoin-ui` (hors `node_modules`) ;
  `outils/assembler-videos-ovh.mjs` ne fait que ré-échantillonner à 25 i/s (`fps=25`, l. 91 ; `-r 25`, l. 55),
  prolonger la dernière image (`tpad=stop_mode=clone`, l. 92) et couper à la durée totale (`-t`, l. 94), qui n'est
  jamais inférieure à la vidéo (`planDeLaVoix`, `outils/videos-ovh/montage.mjs` l. 79-86).
- Playwright 1.62 horodate chaque image à l'heure de son affichage (`frameSwapWallTime`, `FfmpegVideoRecorder` de
  `playwright-core`) : dans les vidéos brutes, les images sont espacées de **40 ms exactement** (1 077 images pour
  43,04 s dans `OVH-1.1-1`, 1 564 pour 62,52 s dans `OVH-2.2-3`, 2 546 pour 101,8 s dans `OVH-5.5-1`).
- Chaque vidéo montée a la durée de sa vidéo brute ; aucune vidéo n'est plus longue que son essai (rapport
  vidéo / durée murale ≤ 1,02 ; 81 cas sur 98 entre 0,95 et 1,02 ; les 17 autres perdent 1 à 13,5 s, temps passé
  hors enregistrement — avant la première image ou après la fermeture du contexte).

**Ce qui donne l'impression d'accéléré, et ce qui ramène à la vitrine** — dans les essais, non dans le montage :

| # | Cause | Fichier : ligne | Mesure | Correctif pour US-628 |
|---|---|---|---|---|
| 1 | **Retour à la vitrine à chaque cas.** Une session reprise ouvre `page.goto('/')`, qui est la **vitrine publique** (`app.routes.ts` l. 46-51 : `''` → `Vitrine`, sans redirection d'une personne connectée), puis attend jusqu'à 15 s une adresse autre que `/` qui ne vient jamais (`waitForURL(…, { timeout: 15_000 }).catch(…)`), puis le cas saute à son écran par `page.goto` (`ouvrir`, l. 143-147). | `e2e/ovh/librairie/ovh.ts` l. 77-79 et 143-147 | 75 cas sur 98 commencent par ≥ 15 s avant la première phrase (médiane 16,4 s, jusqu'à 26,6 s) ; **22 min** de vitrine et d'attente dans le film de 1 h 29 (image de `OVH-2.2-3` à 10 s : la vitrine). | Un contexte par profil, connexion unique par l'écran réel, navigation par les menus (§ 2.3) ; si une session est reprise, l'ouvrir sur `/accueil`, jamais sur `/`. |
| 2 | **Gestes à la vitesse de l'automate.** La seule cadence est l'attente de la phrase **avant** le geste (`dire` attend `dureeMs + 300 ms`) ; les gestes qui suivent s'enchaînent sans tenue : `fill` pose un champ entier d'un coup, `click` sans pointeur visible, plusieurs champs et un « Enregistrer » dans la même seconde. | `e2e/ovh/librairie/narration.ts` l. 19 et 64-71 ; `e2e/ovh/*.spec.ts` (190 `fill`, 1 frappe, 0 mouvement de souris) | Fenêtre des gestes entre deux phrases : médiane 1,48 s, 36 fenêtres sous 1 s (478 mesurées). | Aide `geste()` : pointeur qui se déplace, frappe visible, tenue ≥ 1,2 s après chaque geste et après la réponse du serveur (§ 6.1). |
| 3 | **Voix en avance d'un pas.** La phrase décrit le geste avant qu'il ait lieu, puis le geste et son résultat passent pendant la phrase suivante ; seul le dernier résultat est tenu (1,5 s). | `e2e/ovh/librairie/ovh.ts` l. 49 et 120 | — | Dire, faire, **tenir le résultat** pendant ≥ 1,2 s avant la phrase suivante ; la phrase suivante ne commence qu'après la tenue. |
| 4 | **Pages qui défilent en rafale.** `trouverDansLesPages` clique « page suivante » jusqu'à trouver la ligne, sans tenue : la pagination défile comme en avance rapide. | `e2e/ovh/librairie/ovh.ts` l. 154-166 | — | Tenue de 1 s par page, ou filtre/recherche montré à l'écran pour amener la ligne. |
| 5 | **Aucun défilement jusqu'en bas.** Playwright fait apparaître l'élément visé d'un saut ; aucun cas ne descend la page testée. | `e2e/ovh/*.spec.ts` | 0 `mouse.wheel` | Défilement pas à pas en fin de diapositive (§ 6.1, « Bas de page »). |
| 6 | **Origine de la voix approximative.** L'instant zéro des phrases est `Date.now()` à la création de la fixture, non la première image de la vidéo ; tout retard de la première image décale la voix d'autant. | `e2e/ovh/librairie/ovh.ts` l. 51-56 | Écart non mesurable après coup (jusqu'à 13,5 s de temps hors vidéo sur `OVH-1.1-1`). | Origine prise au repère du carton-titre détecté dans l'image (§ 6.2). |
| 7 | **Vidéo retenue par taille.** Quand un cas a plusieurs vidéos (plusieurs pages), le rapporteur garde la plus lourde, qui n'est pas forcément celle de la narration. | `e2e/ovh/rapporteur-ovh.ts` l. 95-101 | — | Un contexte enregistré par profil, nommé ; la vidéo retenue est celle du contexte, non la plus lourde. |

Rien n'a été modifié dans le code de montage : aucune de ces causes n'y est, et leurs correctifs appartiennent au
spec d'US-628, qui reste à écrire en dernier.

## 8. Reste à faire dans US-628

1. Écrire le spec filmé (`e2e/demonstration/us-628/*.spec.ts`, projet Playwright dédié, `workers: 1`) qui lit ces
   JSON : aide `geste()`, carton-titre, défilement, journal de tournage, un contexte par profil, ordre du § 4.
2. Adapter le montage : origine au repère du carton, contrôles du § 6.2, refus des filtres de vitesse dans
   `montage.test.mjs`.
3. Essai de cohérence : chaque diapositive du `.md` égale son entrée JSON ; les 70 critères couverts ; chaque `cle`
   de narration dite une fois.
4. ADR (carton-titre et contexte par profil, amendement d'ADR-0147 et d'ADR-0201).
5. Points à confirmer au premier tournage, signalés dans les diapositives : la transition « Annuler » d'une tâche
   offerte à l'intervenante (`DEMO-INT-33`, geste 9) ; la réception d'une demande par le seul rôle d'inscription
   (`DEMO-INS-05`) ; le contenu exact de l'onglet « Santé » de l'application de l'usagère (`DEMO-USA-08`) ; les
   accès consentis présents sur OVH pour le proche et la résidence (`DEMO-PRO-02`, `DEMO-MDV-02`).

## 9. Tournage (ajouté le 2026-12-15)

Le film se tourne sur une pile locale identique au serveur (mêmes images, même composition), puis OVH est vérifié à part.

```bash
deploiement/pile-de-tournage.sh monter <.env.livraison>      # depuis telesoin/ : http://localhost:14400
# acte 13 : systèmes simulés et VinaSign de bac à sable (images vina-index-patient, vina-poussee, vinasign-*)
TELESOIN_TOURNAGE_SYSTEMES=oui deploiement/pile-de-tournage.sh monter <.env.livraison>
cd telesoin-ui
npm run film:repeter -- 04-pilotage                          # les gestes, sans vidéo ni voix : mise au point
FILM_DIAPOSITIVES=DEMO-PIL-07 npm run film:repeter -- 04-pilotage
npm run film:tourner                                         # les prises filmées, dans l'ordre des actes
npm run film:monter                                          # coupe aux cartons, pose la voix, assemble le film
```

- `us-628/moteur/` : `scene.ts` (pointeur, frappe, navigation, défilement), `tournage.ts` (carton, voix, contrôles,
  journal), `calques.ts`, `scenario.ts`. Chaque fichier d'acte associe un geste à chaque `cle` du JSON.
- Le montage coupe au carton-titre : une diapositive manquée se retourne seule (`FILM_DIAPOSITIVES`), la dernière prise
  réussie l'emporte.
- `avant`, `depart` et `apres` d'une mise en scène sont hors champ : préalables par l'API, écran de départ d'une
  diapositive tournée seule, contrôles et remise en état.
