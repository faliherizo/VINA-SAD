# ADR-0108 — Libellés des écrans, interface servie en anglais, et les deux dernières listes codées

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigence** : Devis **1.2** (libellés, listes de valeurs, règles, formulaires et paramètres locaux configurables
  sans développement du fournisseur); **FONC-T03** (aucune liste métier en dur)
- **S'appuie sur** : ADR-0087 (libellés de l'interface surchargés par l'établissement), DYN-04 (rôles de
  l'établissement), DYN-05 (paramètres datés), ADR-0004 (référentiels à attributs sémantiques)
- **Migration** : aucune — Liquibase 147, réservé, n'a pas servi (voir Conséquences)
- **Story** : US-460

## Contexte et problème

ADR-0087 a rendu administrables les libellés **du menu** et du bandeau, en français et en anglais, mais laissait
trois restes au critère 1.2 :

1. le texte propre à chaque écran (titres, boutons, intitulés) restait écrit dans les gabarits Angular — à la
   mesure de ce lot, **3 568 textes visibles dans 140 fichiers**;
2. l'interface n'était servie qu'en français : les surcharges anglaises étaient saisies et validées, mais aucune
   page ne les demandait;
3. deux énumérations du domaine restaient « à migrer » dans `ListesMetierArchitectureTest` : `Role` et
   `NiveauAlerte`.

## Décision

### 1. Les écrans passent aux clés, écran par écran, sous un plafond qui ne fait que baisser

- Un écran déclare ses clés et leur **valeur livrée** dans une constante `LIBELLES_…` (fichier `libelles-*.ts`
  de l'écran); son gabarit écrit `t('ecran.<écran>.<élément>')`, où `t = libellesDeLEcran(LIBELLES_…)` rend la
  surcharge de l'établissement dans la langue servie, sinon le livré — le mécanisme d'ADR-0087, sans dépendance.
- `LibellesDesEcransTest` confronte chaque constante, mot pour mot, à `i18n/interface_fr.properties`, et exige que
  chaque clé livrée (hors menu, couvert par `LibellesDuPlanDeNavigationTest`) soit déclarée par un écran.
- `outils/verifier-libelles.mjs` (`npm run verifier-libelles`) compte, **fichier par fichier**, les textes visibles
  encore en dur (nœuds de texte et attributs `aria-label`, `placeholder`, `title`, `alt`, `label` des gabarits) et
  les compare au plafond consigné dans `outils/libelles-en-dur.json` : un compte qui monte échoue; un compte qui
  baisse échoue aussi tant que le plafond n'est pas abaissé (`-- --consigner`).
- Passés aux clés dans ce lot, **entièrement** : la coquille (en-tête, évitement, messages), l'accueil, la file
  des **demandes de services**, les **services rendus** et le **portail partenaire** (ses panneaux intégrés —
  disponibilités, pièces, services déclarés — restent rédigés en français et l'annoncent); les **niveaux
  d'alerte** (badge) et le renommage d'un rôle de départ. 3 568 → **3 452**
  textes en dur, 140 → 135 fichiers. Les écrans suivants (dossier, agenda, routes, tâches…) suivront le même
  chemin; le plafond l'impose. Un fragment à clé dans un écran encore français annonce sa propre langue.

### 2. L'interface servie en anglais, la page annonçant ce qu'elle affiche

- Un **sélecteur** dans l'en-tête propose l'autre langue, nommée dans sa propre langue et marquée `lang`
  (« English » `lang="en"`, « Français » `lang="fr"`, WCAG 3.1.2); son nom accessible est son texte (2.5.3).
- Le choix est retenu **dans le navigateur** (`localStorage`, lecture protégée) et demandé au serveur par
  `Accept-Language` à chaque lecture des libellés; il s'applique sans recharger la page.
- `<html lang>` suit la langue **servie**, non la langue choisie : tant que les libellés anglais ne sont pas
  arrivés — avant la connexion, ou serveur injoignable — la page affiche ses libellés livrés et s'annonce en
  français (3.1.1). Le contenu principal (`<main lang>`) annonce la langue servie sur un écran listé dans
  `ECRANS_TRADUITS`, **le français ailleurs** : la coquille traduite ne fait pas mentir un écran encore rédigé
  en français (3.1.2). Le vérificateur refuse qu'un écran listé garde un texte en dur. Les messages de la
  coquille annoncent la langue du contenu de l'écran qui les émet; la bannière du soutien, les notifications
  poussées et la confirmation d'identité s'annoncent `fr`.
- **Repli sur le français** à deux niveaux : le catalogue sert la valeur française d'une clé que l'anglais ne
  traduit pas (le fichier anglais ne peut déclarer qu'une clé du français, et ses paramètres doivent être ceux
  du français); l'interface affiche son texte livré pour une clé que le serveur ne rend pas.
  `CatalogueDesLibellesParRessourcesTest` exige toutefois que le fichier anglais **livré** traduise chaque clé.

### 3. `Role` et `NiveauAlerte` : migrations partielles, valeurs sémantiques codées

`ListesMetierArchitectureTest` les reclasse **techniques**, avec leur motif; la liste « à migrer » est vide et son
plafond passe de **2 à 0**.

- **`Role`** porte des décisions d'autorisation : `exigerPermission(permission, Role…)` en repli, licences
  (`consommeUneLicenceDIntervenant`), super-administration, portail partenaire. Une liste éditable de ces valeurs
  permettrait de fabriquer un rôle que le code croit connaître. Ce qui relève de l'établissement l'est déjà ou le
  devient : les **rôles de l'établissement** (nom, permissions, portée) sont administrés depuis DYN-04; un **rôle
  de départ se renomme désormais** (`RolesDEtablissement.modifier` accepte un rôle de départ quand ses
  permissions sont celles du modèle — bouton « Renommer » de `/roles`), mais ses permissions restent celles du
  modèle : aucune autorisation n'est affaiblie. Son ordre d'affichage reste celui du registre (rôles de départ
  d'abord, puis par code).
- **`NiveauAlerte`** : les quatre niveaux et leur ordre sont la priorisation clinique (avis 10.1) que les
  règles d'alerte **communes** (MPOC, IC) désignent et que la file trie **en base**; un établissement qui
  ajouterait un niveau n'aurait aucune règle pour l'émettre ni de rang pour le trier. Ce qu'il règle devient
  administré : le **libellé** de chaque niveau (clés `alerte.niveau.*.libelle`, par langue) et son **délai de
  prise en charge** — quatre paramètres datés du module `telesurveillance`
  (`delaiPriseEnCharge<Niveau>Minutes`, d'une minute à une semaine, défaut : le délai livré) lus par
  `DelaisDePriseEnCharge` et appliqués par la file (`ConsulterFileAlertes`, `Alerte.exigeEscalade(maintenant,
  délai)`).

## Options écartées

- **Tout migrer d'un coup** (3 568 textes) : un changement illisible, intestable écran par écran, qui aurait
  fini en traductions automatiques non relues. Le plafond rend la progression obligatoire sans l'imposer d'un
  bloc.
- **Clés seules dans les gabarits** (sans valeur livrée côté écran) : écarté par ADR-0087 (un serveur
  injoignable viderait l'écran), et rendrait chaque scénario de bout en bout dépendant d'une lecture de plus.
- **`$localize` ou ngx-translate** : mêmes motifs qu'ADR-0087 (un paquet par langue sans surcharge à
  l'exécution, ou une dépendance pour vingt lignes).
- **Annoncer `lang="en"` sur toute la page dès que l'anglais est choisi** : faux sur chaque écran encore
  rédigé en français — un lecteur d'écran y prononcerait le français avec une phonologie anglaise.
- **Préférence de langue au profil, côté serveur** (nouvelle table, Liquibase 147) : elle suivrait la personne
  d'un poste à l'autre, mais ajoutait un stockage, une adresse et un cloisonnement pour un réglage sans enjeu de
  sécurité; la préférence du navigateur répond au besoin, et l'ajout reste possible sans rien défaire.
- **`Role` en référentiel** : affaiblirait la sécurité (voir Décision 3); **`NiveauAlerte` en référentiel** :
  exige d'abord de rattacher les règles d'alerte à l'établissement (`regle_alerte` est commune), hors de ce lot.

## Conséquences

- Positives : un établissement renomme aussi les titres, boutons et intitulés des écrans passés aux clés, en
  français et en anglais; une personne lit l'interface en anglais, la page disant vrai sur sa langue; les
  délais d'escalade et les libellés des niveaux d'alerte, le nom des rôles de départ se règlent sans
  livraison; FONC-T03 n'a plus d'énumération à migrer. Preuves : `CatalogueDesLibellesTest`,
  `CatalogueDesLibellesParRessourcesTest`, `LibellesDesEcransTest`, `ListesMetierArchitectureTest`,
  `RolesDEtablissementTest`, `AlerteTest`, `DelaisDePriseEnChargeTest`, `CasDUtilisationTest`, BDD US-460,
  Karma `libelles.spec.ts`, `langues.spec.ts`, `badge-niveau.spec.ts`, `roles.spec.ts`, e2e
  `langue-de-l-interface.spec.ts`, vérificateur `verifier-libelles.mjs`.
- Négatives : **3 452 textes** restent écrits dans 135 gabarits — ces écrans s'affichent en français dans une
  page anglaise (leur contenu l'annonce); les chaînes rédigées dans le code TypeScript (messages, valeurs
  calculées) ne sont pas comptées par le vérificateur; les valeurs venues du serveur (référentiels, états) et le
  format des dates restent en français; la préférence de langue ne suit pas la personne d'un navigateur à
  l'autre. Le vérificateur est un script, comme les autres `verifier-*` : il n'est pas lancé par `mvn verify`.
- Reste (critère 1.2 toujours 🟡) : migration des écrans restants sous le plafond; « règles » hors formulaires;
  DYN-06; question 1.2 (« administrateurs du FOURNISSEUR ») ouverte.

## Complément du 2026-11-25 — les autres écrans passent aux clés

- **Mesure** : 3 651 → **153** textes visibles en dur dans les gabarits (`verifier-libelles.mjs`). Les 153 restants sont
  tous dans `services-rendus/` (108) et `facturation/` (45), repris par d'autres lots. Le vérificateur lit désormais une
  balise entière (un `>` dans la valeur d'un attribut ne la ferme plus) : une dizaine des textes comptés était du code.
- **Textes du code TypeScript** : messages, listes et fonctions de présentation des modules passent aussi aux clés.
  Une fonction de présentation reçoit la traduction de l'écran (`traduire`, par défaut la valeur livrée — `livre(…)`);
  une liste devient une fonction dont les libellés sont des accesseurs, pour suivre un changement de langue sans
  recharger. Un texte à pluriel a une clé par forme. Les paramètres nuls s'affichent vides, comme dans un gabarit.
- **Langue annoncée par composant** : `libellesDeLEcran` tient à jour l'attribut `lang` de l'élément du composant; un
  panneau traduit posé dans un écran encore français (ou l'inverse) dit vrai sur lui-même. Un écran qui garde des
  textes français déclare `{ traduit: false }` : il s'affiche **et** s'annonce tout entier en français, avec ses valeurs
  livrées. `{ annonce: false }` sert aux enveloppes qui montrent le contenu d'un autre (dialogue).
- **`ECRANS_TRADUITS`** : 84 adresses, segments variables compris (`/demandes/:identifiant`). N'y sont pas : la connexion,
  le mode d'emploi, les nouveautés, le dictionnaire de données et la gouvernance de l'IA (documents servis en
  français), les écrans des deux lots ci-dessus.
- **Restes connus** : valeurs et messages venus du serveur (référentiels, états, refus), titres d'onglet
  (`app.routes.ts`), titres des messages d'erreur réseau et des gardes (`noyau/intercepteurs.ts`, `garde-*.ts`), messages du
  langage d'expressions (`partage/expressions.ts`) et de validation des fiches (`partage/evaluation-formulaire.ts`), format
  des dates, contenu du mode d'emploi. Les traductions n'ont pas été relues par une personne de langue anglaise.
  La réponse de `GET /api/interface/libelles` passe d'environ 400 à 5 454 clés; une surcharge reste limitée à
  200 caractères, en deçà de certains textes livrés. Le paquet initial de l'interface mesure 538 ko
  (avertissement à 500 ko, erreur à 1 Mo).

### Suite du 2026-11-25 — zéro texte en dur, langue des refus, taille de la lecture

- **Mesure** : **0** texte visible en dur dans les gabarits; `services-rendus/` et `facturation/` sont passés aux clés;
  **87** adresses dans `ECRANS_TRADUITS`; 5 899 clés livrées. Le plafond est à zéro : un texte ajouté en dur échoue.
- **WCAG 3.1.2** : messages réseau, gardes et **titres d'onglet** (`TitresDesPages`) passent par une clé. Un refus rédigé
  par le serveur reste en français et l'annonce : l'intercepteur le retient (`RefusDuServeur`), le message et l'alerte
  de l'écran (`[tsRefusDuServeur]`) portent `lang="fr"`.
- **Terminologie anglaise — à valider** : « usager » se traduit par *patient*, le terme du menu existant; *client* est
  réservé au sens technique (clients de l'API externe, certificat client). **Aucune traduction n'a été relue par une
  personne de langue anglaise.**
- **`GET /api/interface/libelles`** : 488 Ko en français (467 en anglais), **121 Ko (120) une fois compressés** (gzip 6; environ
  148 Ko au niveau 1, celui de nginx par défaut). La compression du mandataire couvre aussi l'API (`gzip_proxied any`);
  une empreinte faible (`ETag`) et `Cache-Control: no-cache, private` rendent un 304 sans corps tant que rien n'a changé.
- **Longueur d'une surcharge** : 200 → **1 000** caractères (domaine, colonne — Liquibase 149); le plus long texte livré en compte
  522, et un essai refuse tout texte livré plus long que la limite. L'écran des libellés les montre par cinquante.
- **Restes** : valeurs venues du serveur (référentiels, états), format des dates, messages du langage d'expressions et de
  validation des fiches, documents servis en français (mode d'emploi, nouveautés, dictionnaire de données, gouvernance de
  l'IA), connexion; un refus du serveur inséré dans une phrase traduite (publication d'un cycle de vie, export du dossier)
  n'est pas annoncé à part. Le paquet initial mesure 546 ko.
