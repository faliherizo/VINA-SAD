# Maquettes des pages web — fils de fer

> Révision 2026-11-16. Fils de fer ASCII (~100 colonnes) des écrans référencés dans le
> [backlog](../03_roadmap_stories/02_backlog_stories.md). Ce ne sont pas des exigences du Devis : les
> écrans SAD sont des **PROPOSITIONS**. Pile : Angular 21 (web), Expo (mobile intervenant).

## Conventions communes

- **Navigation calculée par le serveur** (`GET /api/moi/navigation`, ADR-0008) : le menu ne montre que
  les modules actifs du tenant et les permissions de l'utilisateur. Une URL d'un module inactif affiche
  la page « Module indisponible » (pas d'erreur technique).
- **Toute liste métier** (select, autocomplétion, filtre, pastille de statut) est un
  `ts-selection-referentiel` ou se résout par l'API référentiel (ADR-0006) : aucune valeur en dur.
  Une valeur désactivée reste affichée dans l'historique avec la mention « (désactivée) ».
- En-tête fixe : le contenu commence **sous** l'en-tête (marge = hauteur de l'en-tête), jamais dessous.
- Largeurs vérifiées en E2E : 390, 768, 1280, 1680 px; aucun défilement horizontal; aucun chevauchement.
- Cibles ≥ 24 px (écrans professionnels), ≥ 44 px (mobile intervenant et écrans usager).
- Contraste calculé ≥ 4,5:1 (texte), ≥ 3:1 (limites de composants, 1.4.11), thèmes clair et sombre.
- États à couvrir dans **chaque** écran (axe-core dans chacun) : chargement (`aria-busy`), vide,
  erreur (message qui dit quoi corriger, lié au champ par `aria-describedby`), succès annoncé par une
  région `aria-live="polite"`, dialogue ouvert (focus piégé dans le dialogue, rendu à l'élément
  déclencheur à la fermeture, `Échap` ferme), module inactif.
- Ordre de tabulation = ordre visuel : lien d'évitement « Aller au contenu » → en-tête → menu → contenu → pied.

Légende : `[Bouton]` · `( ) radio` · `[x] case` · `[▼ liste]` = `ts-selection-referentiel` ·
`[____]` champ · `(o--)` interrupteur actif / `(--o)` inactif · `‹›` pagination.

## Correspondance avec les maquettes SVG/PNG existantes

| Maquette existante (`svg/`, `png/`) | Écrans de ce document | Évolution |
|---|---|---|
| `01_tableau_de_bord` | SAD-08 | Indicateurs issus du catalogue; filtres par référentiel |
| `02_dossier_personne` | SAD-02 | Onglets selon modules actifs |
| `03_planification` | SAD-05 | Agenda par intervenant, conflits, récurrences |
| `04_intervention_terrain` | SAD-06, SAD-07 | Mobile hors ligne + note signée |
| `05_configuration` | TA-01, TA-02, TA-03, TA-06, TA-07 | Éclaté en écrans d'administration du tenant |
| `06_securite_export` | CO-01, CO-02, CO-03, SA-06 | Séparation tenant / super-admin |
| — (nouveau) | SA-01 à SA-08, TA-04, TA-05, CO-04, SAD-01, SAD-03, SAD-04 | Espace super-admin et écrans manquants |

---

# Espace super-administrateur (exploitant de la plateforme)

Aucun écran de cet espace n'affiche de donnée de santé. Permission : `plateforme.administrer`.

## SA-01 — Liste des tenants

- **Objectif** : voir tous les établissements raccordés, leur état, leur contrat et leurs modules.
- **Permission / module** : `plateforme.administrer` · module plateforme (toujours actif).
- **Story** : US-101.

```
+----------------------------------------------------------------------------------------------+
| [Aller au contenu]  VINA Plateforme · Exploitation                 Mme Exploitante ▾  [Aide] |
+----------------------+-----------------------------------------------------------------------+
| ▸ Tenants            | Tenants                                          [+ Inscrire un tenant]|
|   Catalogue modules  |-----------------------------------------------------------------------|
|   Modèles            | Rechercher [__________________]  État [▼ etat-tenant]  Région [▼ ...] |
|   Licences           |                                                       [Filtrer]       |
|   Hébergement        |-----------------------------------------------------------------------|
|   Registre IA        | Code   | Nom                        | État        | Lot | Fin contrat|Mod.|
|   Journal plateforme | GASP   | Santé Québec Gaspésie      | ● Actif     | 1   | 2031-01-31 | 7 |
|                      | BSL    | Santé Québec Bas-St-Laurent| ● Actif     | 2   | 2030-01-31 | 9 |
|                      | DEMO   | Démonstration              | ○ Préparation| —  | —          | 12|
|                      |-----------------------------------------------------------------------|
|                      | 3 tenants                                          ‹ 1 ›              |
+----------------------+-----------------------------------------------------------------------+
```

**Téléphone 390 px** : le menu passe dans un bouton « Menu » (dialogue latéral); le tableau devient une
liste de cartes (Code — Nom / État / Lot / Fin du contrat), chaque carte est un lien de 44 px de haut.

- **Composants** : tableau sémantique (`<table>`, `<th scope="col">`, `<caption>` visuellement
  masquée), filtres `ts-selection-referentiel` (`etat-tenant`, `region-hebergement`, portée plateforme),
  pastille d'état = libellé + forme (● / ○), jamais la couleur seule.
- **États** : chargement; vide (« Aucun tenant. Inscrivez le premier établissement. » + bouton);
  erreur réseau avec [Réessayer]; filtre sans résultat.
- **Accessibilité** : la ligne entière n'est pas cliquable — le **nom** est le lien (cible ≥ 24 px);
  tri annoncé par `aria-sort`; résultat du filtre annoncé (« 2 tenants affichés »).

## SA-02 — Fiche d'un tenant (onglets)

- **Objectif** : gérer contrat, modules, administrateurs et hébergement d'un tenant.
- **Permission** : `plateforme.administrer` · **Stories** : US-101, US-102, US-104, US-311.

```
+----------------------------------------------------------------------------------------------+
| Tenants › Santé Québec Gaspésie (GASP)                 État : ● Actif   [Suspendre] [Clôture…]|
+----------------------------------------------------------------------------------------------+
| [Contrat]  [Modules]  [Administrateurs]  [Hébergement]  [Journal]                             |
|----------------------------------------------------------------------------------------------|
| Onglet MODULES                                                                                |
| Module                       Version  Dépend de                    Actif      Effectif du      |
| usager                       2.1.0    —                            (o--) Oui  2027-02-01       |
| organisation                 1.4.0    —                            (o--) Oui  2027-02-01       |
| sad-demande                  1.0.0    usager, formulaires          (o--) Oui  2027-04-01       |
| sad-planification            1.0.0    usager, organisation         (o--) Oui  2027-04-01       |
| sad-terrain                  1.0.0    sad-planification            (--o) Non  [Activer…]       |
| telesurveillance             3.2.0    usager                       (--o) Non  [Activer…]       |
| ia-assistance  ⚠ autorisation 0.9.0   usager                       (--o) Non  Autorisation requise|
|----------------------------------------------------------------------------------------------|
| ⓘ Désactiver un module masque ses écrans et refuse ses API. Les données sont conservées.     |
+----------------------------------------------------------------------------------------------+

Dialogue « Activer sad-terrain »
+--------------------------------------------------+
| Activer « Application terrain »                  |
| Dépendances : sad-planification ✓ active          |
| Date d'effet [2027-05-01]                         |
| Configuration                                     |
|  Durée de cache hors ligne (h) [24___] (1 à 72)   |
|                         [Annuler]  [Activer]       |
+--------------------------------------------------+
```

Autres onglets : **Contrat** (n° AO, lot `[▼ lot]`, début, fin initiale, options restantes, date limite
d'avis = fin − 30 j calculée, bons de commande); **Administrateurs** (liste, [Ouvrir le premier compte
administrateur], aucun rôle clinique proposable); **Hébergement** (lieux primaire, relève, sauvegarde
avec pays — refus si pays ≠ Canada sans autorisation, lien SA-08).

**Téléphone 390 px** : onglets en liste déroulante native `<select>` d'onglets ou défilement des
onglets **à l'intérieur** de la barre (sans débordement de page); la ligne module devient une carte :
nom, version, dépendances, interrupteur pleine largeur.

- **Composants** : onglets ARIA (`role="tablist"`, flèches gauche/droite), interrupteur
  `role="switch"` avec `aria-checked` et libellé « Activer sad-terrain », dialogue modal.
- **États** : désactivation refusée (« telesurveillance ne peut être désactivé : objets-connectes
  en dépend ») affichée dans le dialogue, liée au bouton; module IA sans autorisation : interrupteur
  remplacé par un lien « Enregistrer une autorisation » (SA-07); tenant suspendu : bandeau d'état.
- **Accessibilité** : l'avertissement ⚠ a un texte (« autorisation requise »), pas une icône seule;
  la confirmation de suspension demande de saisir le code du tenant (action à conséquence).

## SA-03 — Catalogue des modules

- **Objectif** : consulter les modules déclarés par le code déployé (lecture seule).
- **Permission** : `plateforme.administrer` · **Story** : US-103.

```
+----------------------------------------------------------------------------------------------+
| Catalogue des modules                       Version plateforme 4.2.0 · généré au démarrage   |
|----------------------------------------------------------------------------------------------|
| ▾ sad-planification  1.0.0                                 Activé dans 2 tenants             |
|   Dépend de : usager, organisation                                                           |
|   Permissions : visite.consulter · visite.planifier · visite.reaffecter                      |
|   Référentiels fournis : etat-visite · motif-annulation-visite · type-recurrence             |
|   Paramètres : visite.duree-defaut (durée, 15–240 min) · visite.marge-deplacement            |
|   Navigation : Planification › Agenda                                                        |
| ▸ sad-terrain  1.0.0                                       Activé dans 0 tenant              |
| ▸ ia-assistance  0.9.0   ⚠ requiert une autorisation IA     Activé dans 0 tenant             |
| ▸ telesurveillance  3.2.0  (retiré le —)                                                     |
+----------------------------------------------------------------------------------------------+
```

- **Composants** : accordéons (`<details>/<summary>` ou boutons `aria-expanded`), listes `<ul>`.
- **États** : module retiré du code (mention « retiré le … », non activable); chargement; erreur.
- **Accessibilité** : en-tête de chaque accordéon = bouton ≥ 24 px; pas d'action d'écriture sur cet écran.

## SA-04 — Modèles de paramétrage

- **Objectif** : gérer les gabarits (référentiels, rôles, paramètres, formulaires, workflows) et les appliquer.
- **Permission** : `plateforme.administrer` · **Story** : US-106.

```
+----------------------------------------------------------------------------------------------+
| Modèles de paramétrage                                               [+ Nouvelle version]     |
|----------------------------------------------------------------------------------------------|
| Modèle                Version  Contenu                          Appliqué à        Actions     |
| sad-quebec-base       1.3      42 référentiels · 9 rôles · 18 p.  GASP, BSL       [Voir][Appliquer]|
| telesurveillance-base 2.0      11 référentiels · 3 rôles          —               [Voir][Appliquer]|
| demonstration         5.1      jeu complet (non production)       DEMO            [Voir]      |
|----------------------------------------------------------------------------------------------|
Dialogue « Appliquer sad-quebec-base 1.3 à … »
  Tenant [▼ tenant]   ( ) Ajouter seulement ce qui manque   ( ) Aligner (écrase)  
  [Simuler]  → Aperçu : 3 ajouts · 0 remplacement · 39 inchangés        [Annuler] [Appliquer]
```

- **États** : `demonstration` refusé pour un tenant en production (message explicite); rapport
  d'application consultable; simulation obligatoire avant application.
- **Accessibilité** : radios groupées dans `<fieldset>` avec `<legend>`; l'aperçu est annoncé en région live.

## SA-05 — Licences et bons de commande

- **Objectif** : suivre plafonds de licences d'intervenant par tenant (Contrat 9.04).
- **Permission** : `plateforme.administrer` · **Story** : US-107.

```
+----------------------------------------------------------------------------------------------+
| Licences                                                                                      |
| Tenant      Bons de commande       Plafond   Utilisées   Seuil d'alerte   État               |
| GASP        BC-2027-014, BC-…      120       96 (80 %)   90 %             Normal             |
| BSL         BC-2027-002            200       189 (95 %)  90 %             ⚠ Seuil dépassé    |
|                                                         [Ajouter un bon de commande]          |
+----------------------------------------------------------------------------------------------+
```

- **Composants** : barre de progression `role="meter"` avec texte « 189 sur 200 ».
- **États** : plafond atteint (création de compte bloquée côté tenant, dérogation tracée); vide.
- **Accessibilité** : l'état « Seuil dépassé » a un texte, pas seulement une couleur.

## SA-06 — Clôture, réversibilité et destruction

- **Objectif** : piloter la sortie d'un tenant : extraction ≤ 30 j (10.06), destruction et attestation ≤ 60 j (10.23.06).
- **Permission** : `plateforme.administrer` · **Stories** : US-304, US-305.

```
+----------------------------------------------------------------------------------------------+
| Tenants › BSL › Clôture du contrat                        État : ◐ En clôture                 |
|----------------------------------------------------------------------------------------------|
| Expiration du contrat : 2030-01-31                                                            |
| 1. Paquet de réversibilité   Échéance 2030-03-02 (30 j)   ✓ Remis le 2030-02-10  [Manifeste] |
| 2. Validation par l'organisme                              ✓ Acceptée le 2030-02-17           |
| 3. Destruction (NIST 800-88)  Échéance 2030-04-01 (60 j)   ◐ En cours  7/9 contrôles          |
|    [x] Base   [x] Objets   [x] Caches   [x] Préproduction  [x] Conteneurs   [x] Billetterie   |
|    [x] Sauvegardes (clé détruite)  [ ] Clés et secrets  [ ] Vérification finale               |
| 4. Attestation (annexe 10.23.06 C)                          ○ À produire                     |
|                                  [Journal d'effacement]  [Produire l'attestation] (désactivé) |
+----------------------------------------------------------------------------------------------+
```

- **États** : étape bloquée tant que la précédente n'est pas terminée (bouton désactivé **avec
  explication** liée par `aria-describedby`); échéance dépassée (texte « en retard de 3 jours »).
- **Accessibilité** : liste ordonnée `<ol>`; cases de contrôle en lecture seule rendues comme liste
  d'états (pas de cases cochables trompeuses); confirmation finale par saisie du code tenant.

## SA-07 — Registre des autorisations IA

- **Objectif** : enregistrer l'autorisation écrite exigée avant toute activation IA (Contrat 10.26).
- **Permission** : `plateforme.administrer` · **Story** : US-310.

```
+----------------------------------------------------------------------------------------------+
| Registre IA                                                     [+ Enregistrer une autorisation]|
| Tenant | Module         | Finalité                  | Accordée   | Retirée | Écrit (réf.)      |
| GASP   | ia-assistance  | Aide à la rédaction       | 2027-09-01 | —       | LET-2027-118      |
|----------------------------------------------------------------------------------------------|
| Formulaire                                                                                    |
| Tenant [▼]  Module [▼ modules IA]  Finalité [______________________________]                  |
| Catégories de données [▼ categorie-donnees (multiple)]  Pseudonymisées ( ) Oui ( ) Non        |
| Tiers / sous-traitants [▼ sous-traitant]  Lieu de traitement [▼ lieu-hebergement]            |
| Mesures de sécurité et de transparence [_______________________________________]             |
| Référence de l'écrit [__________]  Date d'effet [____]          [Annuler] [Enregistrer]       |
+----------------------------------------------------------------------------------------------+
```

- **États** : retrait (date d'effet → désactivation automatique du module); lieu hors Canada refusé sans autorisation 10.23.04.
- **Accessibilité** : champs obligatoires signalés par le texte « (obligatoire) »; résumé d'erreurs en tête avec liens vers les champs.

## SA-08 — Hébergement et sous-traitants

- **Objectif** : tenir le registre des lieux d'hébergement (primaire, relève, sauvegarde, billetterie…) et des sous-contractants approuvés.
- **Permission** : `plateforme.administrer` · **Story** : US-311.

```
+----------------------------------------------------------------------------------------------+
| Hébergement et sous-traitance                                                                 |
| Sous-traitant     NEQ        Rôle              Approuvé le   RENA vérifié   Lieux              |
| Hébergeur A       11xxxxxxx  IaaS              2027-02-01    ✓ 2027-01-28   Montréal, Québec   |
| Billetterie B     —          Soutien           ⚠ En attente  —              Toronto            |
|----------------------------------------------------------------------------------------------|
| Lieu            Usage [▼ usage-hebergement]  Adresse              Pays [▼]   Tenants          |
| MTL-1           Primaire                      …                    Canada      GASP, BSL        |
| QC-2            Sauvegarde                    …                    Canada      GASP, BSL        |
|                                   [Exporter l'annexe 7.00]  [Exporter l'annexe 10.13.02]      |
+----------------------------------------------------------------------------------------------+
```

- **États** : sous-traitant non approuvé → aucun lieu associable; pays ≠ Canada → blocage avec motif.
- **Accessibilité** : deux tableaux distincts avec titres `<h2>`; exports annoncés à la fin du téléchargement.

---

# Espace administrateur du tenant

Permission principale : `referentiel.administrer`, `role.administrer`, `parametre.administrer`,
`formulaire.publier`, `workflow.publier` selon l'écran. Aucun écran ne s'ouvre pour un module inactif.

## TA-01 — Liste des référentiels

- **Objectif** : voir toutes les listes administrables des modules actifs.
- **Permission** : `referentiel.administrer` · **Stories** : US-202, US-203.

```
+----------------------------------------------------------------------------------------------+
| [Aller au contenu]  Santé Québec Gaspésie · Administration           M. Admin ▾   [Aide]     |
+----------------------+-----------------------------------------------------------------------+
| Comptes              | Référentiels                                                          |
| Rôles                | Rechercher [______________]  Module [▼ module actif]                  |
| ▸ Référentiels       |-----------------------------------------------------------------------|
| Paramètres           | Référentiel                  Module              Valeurs  Modifié     |
| Organisation         | Type d'intervention          sad-planification   12 (2 désact.) 2027-03-02|
| Formulaires          | Motif d'annulation de visite sad-planification   7       2027-02-15  |
| Cycles de vie        | Profession                   organisation        14       2027-02-01  |
| Notifications        | Catégorie d'allergie         dossier-sante       4        2027-02-01  |
|                      | Priorité de demande          sad-demande         4        2027-03-20  |
|                      |                                                     ‹ 1 2 3 ›         |
+----------------------+-----------------------------------------------------------------------+
```

- **États** : vide (aucun module actif fournissant un référentiel); chargement; erreur.
- **Accessibilité** : le libellé du référentiel est le lien vers TA-02; le nombre de valeurs désactivées est en texte.

## TA-02 — Édition d'un référentiel

- **Objectif** : administrer les valeurs : ajout, libellés fr/en, ordre, attributs sémantiques, désactivation, import CSV.
- **Permission** : `referentiel.administrer` · **Stories** : US-202 (ADR-0004, ADR-0006, ADR-0017).

```
+----------------------------------------------------------------------------------------------+
| Référentiels › Type d'intervention   (module sad-planification)  [Importer CSV] [Exporter CSV]|
|----------------------------------------------------------------------------------------------|
| Afficher : (o) Actives  ( ) Toutes                                    [+ Ajouter une valeur] |
| Ordre | Code        | Libellé (fr-CA)        | Libellé (en-CA) | Compte visite | Code I-CLSC |  |
|  [↑↓] | VAD         | Visite à domicile      | Home visit      | Oui           | 1234        |[Modifier]|
|  [↑↓] | TEL         | Appel téléphonique     | Phone call      | Non           | 5678        |[Modifier]|
|  [↑↓] | VIS-CONJ    | Visite conjointe       | —               | Oui           | 1235        |[Modifier]|
|   —   | SOUT-TECH   | Soutien technique (désactivée)  | —      | Non           | —           |[Réactiver]|
+----------------------------------------------------------------------------------------------+
Panneau latéral « Modifier VIS-CONJ »  (dialogue non modal sur grand écran, page sur téléphone)
  Code [VIS-CONJ] (non modifiable après création)
  Libellé fr-CA (obligatoire) [Visite conjointe______]   Libellé en-CA [______________]
  Attributs sémantiques (définis par le module)
    Compte comme visite réalisée  (o--) Oui
    Requiert une cosignature       (--o) Non
  Codes externes  I-CLSC [1235]  SNOMED CT [________]
  Valide du [2027-03-01] au [________]
                                         [Désactiver]  [Annuler]  [Enregistrer]

Dialogue « Importer un CSV »
  Fichier [Choisir…]  → Aperçu (simulation) : 5 ajouts · 2 modifications · 1 erreur
  Ligne 7 : « libelle_fr » est vide — ajoutez un libellé français.         [Annuler] [Appliquer]
```

**Téléphone 390 px** : le tableau devient une liste de cartes; le réordonnancement passe par les boutons
« Monter / Descendre » (pas de glisser-déposer seul — 2.5.7); le panneau devient une page.

- **États** : valeur référencée → bouton « Supprimer » absent, seule « Désactiver » est offerte
  (explication affichée); conflit de version (« modifiée par X à 10 h 12 — recharger »); import avec erreurs.
- **Accessibilité** : boutons ↑↓ avec libellés « Monter Visite conjointe »; nouvel ordre annoncé;
  attributs = interrupteurs avec libellé complet; le glisser-déposer a toujours une alternative par boutons.

## TA-03 — Rôles et permissions

- **Objectif** : composer des rôles à partir des permissions des modules actifs.
- **Permission** : `role.administrer` · **Story** : US-204 (ADR-0007).

```
+----------------------------------------------------------------------------------------------+
| Rôles                                                                     [+ Nouveau rôle]    |
| Rôle                    Comptes  Consomme une licence   Actif                                 |
| Intervenant SAD         84       Oui                    Oui        [Modifier]                 |
| Coordonnateur           6        Oui                    Oui        [Modifier]                 |
|----------------------------------------------------------------------------------------------|
| Modifier « Coordonnateur »                                                                    |
| Libellé fr-CA [Coordonnateur____]  Consomme une licence (o--)                                |
| Permissions par module                                         Rechercher [__________]        |
|  ▾ sad-planification                                                                          |
|     [x] visite.consulter      Consulter l'agenda                                              |
|     [x] visite.planifier      Planifier une visite                                            |
|     [x] visite.reaffecter     Réaffecter une visite                                           |
|  ▾ sad-notes                                                                                  |
|     [ ] note.signer           Signer une note  ● donne accès à des renseignements de santé   |
|  ▸ telesurveillance  (module inactif — permissions indisponibles)                             |
|                                                               [Annuler] [Enregistrer]         |
+----------------------------------------------------------------------------------------------+
```

- **États** : module inactif (groupe replié, désactivé, avec motif); tentative d'auto-attribution
  refusée (message); rôle utilisé → désactivation avec avertissement du nombre de comptes touchés.
- **Accessibilité** : chaque groupe = `<fieldset>` + `<legend>`; marqueur « renseignements de santé » en texte.

## TA-04 — Paramètres

- **Objectif** : valoriser les paramètres typés déclarés par les modules.
- **Permission** : `parametre.administrer` · **Story** : US-205.

```
+----------------------------------------------------------------------------------------------+
| Paramètres                                     Module [▼ module actif]                         |
| Paramètre                          Valeur               Bornes        Origine     Modifié     |
| visite.duree-defaut                [45] min             15 – 240      Tenant      2027-03-02  |
| note.delai-verrouillage            [24] h               1 – 168       Modèle      —           |
| interface.fuseau                   [▼ fuseau]           —             Défaut      —           |
| audit.retention                    [13] mois            12 – 120      Tenant      2027-02-01  |
|                                                      [Historique]  [Annuler] [Enregistrer]    |
+----------------------------------------------------------------------------------------------+
```

- **États** : valeur hors bornes (« Entrez une durée entre 15 et 240 minutes »); retour au défaut; historique.
- **Accessibilité** : bornes rattachées au champ par `aria-describedby`; unité dans le libellé.

## TA-05 — Organisation

- **Objectif** : gérer la structure (installations, territoires, équipes, points de service), hiérarchique et datée.
- **Permission** : `organisation.administrer` · **Story** : US-206.

```
+----------------------------------------------------------------------------------------------+
| Organisation                                                    [+ Ajouter une unité]         |
| Arborescence                         | Détail : Équipe SAD Chandler                           |
| ▾ CISSS Gaspésie                     | Type [▼ type-unite]  Parent [▼ unité]                  |
|   ▾ Territoire Rocher-Percé          | Nom [Équipe SAD Chandler]                               |
|     ▸ Équipe SAD Chandler  ◀         | Valide du [2027-02-01] au [______]                     |
|     ▸ Équipe SAD Percé               | Intervenants affectés (12)        [Affecter…]           |
|   ▸ Territoire Côte-de-Gaspé         |                                  [Annuler][Enregistrer]|
+----------------------------------------------------------------------------------------------+
```

**Téléphone 390 px** : arborescence puis détail sur deux pages successives (fil d'Ariane de retour).

- **Composants** : arbre ARIA (`role="tree"`, flèches, `aria-expanded`).
- **États** : unité fermée (date de fin) grisée **et** libellée « fermée le … »; déplacement refusé s'il crée un cycle.

## TA-06 — Concepteur de formulaires

- **Objectif** : créer, prévisualiser, publier une version de formulaire (évaluation, note, demande).
- **Permission** : `formulaire.publier` · **Story** : US-207 (ADR-0010).

```
+----------------------------------------------------------------------------------------------+
| Formulaires › Évaluation initiale SAD   v3 (brouillon)  · v2 publiée     [Prévisualiser]      |
|----------------------------------------------------------------------------------------------|
| Palette          | Structure                                      | Propriétés du champ       |
| [+ Section]      | ▾ Section 1 — Contexte                         | Clé [mobilite_aide]       |
| [+ Texte]        |    · Motif de la demande (texte)               | Libellé [Aide à la mobilité]|
| [+ Nombre]       |    · Mode de vie [référentiel: milieu-de-vie]  | Type : Référentiel        |
| [+ Date]         | ▾ Section 2 — Autonomie                        | Référentiel [▼ type-ref.] |
| [+ Référentiel]  |    · Aide à la mobilité ◀                       | Obligatoire (o--)         |
| [+ Échelle]      |    · Score (calcul)                            | Indexé pour indicateurs (o--)|
| [+ Signature]    |                                                | Afficher si : [Mode de vie] = [▼]|
|------------------+------------------------------------------------+---------------------------|
| Contexte [▼ contexte-formulaire]       [Valider]  [Soumettre à publication]  [Publier v3]     |
+----------------------------------------------------------------------------------------------+
```

**Téléphone** : concepteur non prévu sous 768 px (message « Utilisez un écran d'au moins 768 px »);
la prévisualisation reste disponible à toutes les largeurs.

- **États** : erreurs de validation (« La condition du champ 7 référence un champ supprimé »);
  version publiée en lecture seule; outil sous licence (avertissement si droit d'usage non saisi).
- **Accessibilité** : ajout de champ au clavier (bouton de palette → insertion après le champ courant);
  réordonnancement par boutons; prévisualisation = rendu réel, contrôlé par axe-core.

## TA-07 — Concepteur de cycle de vie (workflow)

- **Objectif** : définir états (valeurs de référentiel), transitions, permissions, gardes et minuteries.
- **Permission** : `workflow.publier` · **Story** : US-208 (ADR-0011).

```
+----------------------------------------------------------------------------------------------+
| Cycles de vie › Demande SAD   v2 (brouillon)                               [Valider] [Publier]|
|----------------------------------------------------------------------------------------------|
| États (référentiel etat-demande-sad)        | Transitions                                    |
|  Reçue          initial                     | De         Vers        Permission       Garde   |
|  En triage                                  | Reçue      En triage   demande.trier    —       |
|  En attente     compte dans liste d'attente | En triage  En attente  demande.trier    complète|
|  Acceptée                                   | En triage  Refusée     demande.decider  motif requis|
|  Refusée        terminal                    | En attente Acceptée    demande.decider  —       |
|                                             | [+ Transition]                                  |
| Minuterie : « En attente » > délai cible de la priorité → tâche au coordonnateur              |
| Vue graphique (lecture seule) : Reçue → En triage → En attente → Acceptée ; ↘ Refusée          |
+----------------------------------------------------------------------------------------------+
```

- **États** : validation (« L'état Refusée n'a aucune transition entrante »); version publiée immuable.
- **Accessibilité** : la vue graphique a un équivalent textuel complet (le tableau); aucune information portée par la seule flèche/couleur.

## TA-08 — Notifications (gabarits et règles)

- **Objectif** : définir les gabarits de messages et les règles qui les déclenchent; destinataires désignés par rôle ou relation, jamais par compte.
- **Permission** : `notification.administrer` · **Story** : US-209.

```
+----------------------------------------------------------------------------------------------+
| Notifications                          [Gabarits] [Règles] [Envois]        [+ Nouvelle règle] |
|----------------------------------------------------------------------------------------------|
| Règle : Visite réaffectée                                                     Active (o--)    |
| Événement   [▼ événement déclaré par module : visite.reaffectee]                              |
| Condition   [▼ type-intervention] est [▼ Visite à domicile]   (optionnelle)                   |
| Destinataires [x] Intervenant affecté   [x] Intervenant précédent   [ ] Coordonnateur         |
| Canal       [▼ canal-notification : application, courriel]                                   |
| Gabarit     [▼ Visite modifiée v2]      Langue : fr-CA / en-CA                                 |
| Aperçu : « Votre visite du {date} chez {usager.initiales} a été réaffectée. »                 |
|                                                         [Tester sur un exemple] [Enregistrer] |
+----------------------------------------------------------------------------------------------+
```

**Téléphone 390 px** : onglets en liste déroulante; champs empilés, aperçu sous le formulaire.

- **Composants** : `ts-selection-referentiel` pour événement, type, canal, gabarit; éditeur de gabarit avec variables insérées par bouton (pas de saisie libre de variable inconnue).
- **États** : gabarit utilisant une variable inexistante (« La variable {usager.nom} n'est pas permise : renseignement de santé hors canal autorisé »); règle sans destinataire; onglet Envois vide; échec d'envoi avec motif.
- **Accessibilité** : cases à cocher groupées dans un `fieldset` avec `legend`; aperçu en `aria-live="polite"`; cibles ≥ 24 px.

---

# Conformité

## CO-01 — Journal d'audit

- **Objectif** : consulter et exporter les journaux (date, auteur, action) ≥ 12 mois (Contrat 10.12).
- **Permission** : `audit.consulter` (tenant) · **Story** : US-301 (ADR-0013).

```
+----------------------------------------------------------------------------------------------+
| Journal d'audit                    Intégrité de la chaîne : ✓ vérifiée le 2027-04-02 03:00    |
| Du [2027-03-01] au [2027-03-31]  Acteur [________]  Action [▼ type-acte]  Ressource [▼]       |
|                                                                   [Filtrer] [Exporter]        |
| Date / heure          Acteur           Action               Ressource          Résultat      |
| 2027-03-31 14:02:11   inf.tremblay     note.signer          Note 8f2…          Autorisé      |
| 2027-03-31 13:58:40   coord.leblanc    visite.reaffecter    Visite 51a…        Autorisé      |
| 2027-03-31 13:01:02   admin.gasp       role.modifier        Rôle Coordonnateur Autorisé      |
| 2027-03-30 09:12:55   x.inconnu        dossier.consulter    Usager 7c0…        ✗ Refusé      |
+----------------------------------------------------------------------------------------------+
```

- **États** : chaîne rompue (alerte texte + lien vers CO-03); période > rétention (« données purgées avant le … »).
- **Accessibilité** : dates en format lisible + attribut `datetime`; « Refusé » en texte, pas en rouge seul.

## CO-02 — Export des données

- **Objectif** : obtenir librement, sans frais, un export structuré (10.09, 10.23.03 d vi).
- **Permission** : `donnees.exporter` · **Story** : US-303 (ADR-0014).

```
+----------------------------------------------------------------------------------------------+
| Export des données                                                                            |
| Périmètre  [x] Usagers et dossiers  [x] Référentiels  [x] Formulaires  [ ] Journaux d'audit   |
| Période    Du [____] au [____]       Format : JSON Lines + CSV + dictionnaire (fixe)          |
|                                                                   [Demander l'export]         |
| Demandes                                                                                      |
| 2027-04-02  Complet      ✓ Prêt (2,3 Go)  Expire le 2027-04-09  [Télécharger] [Manifeste]     |
| 2027-03-01  Référentiels ✓ Téléchargé par admin.gasp le 2027-03-01                            |
+----------------------------------------------------------------------------------------------+
```

- **États** : en préparation (progression annoncée), prêt, expiré, échec avec motif.
- **Accessibilité** : cases groupées en `<fieldset>`; taille et format lus avant téléchargement.

## CO-03 — Événements de sécurité

- **Objectif** : registre des événements de sécurité et signalement immédiat (10.23.05 b i–vi).
- **Permission** : `securite.evenements` (fournisseur) / `securite.consulter` (organisme) · **Story** : US-306.

```
+----------------------------------------------------------------------------------------------+
| Événements de sécurité                                              [+ Déclarer un événement] |
| N°       Détecté le        Tenant  Gravité [▼]   État [▼ etat-evenement]   Signalé le         |
| ES-0007  2027-05-12 08:14  GASP    Élevée        Enquête                   2027-05-12 08:31    |
|----------------------------------------------------------------------------------------------|
| Fiche ES-0007                                                                                 |
| i)  Renseignements visés [_____________________]   ( ) inconnus → raison [__________]         |
| ii) Circonstances et cause [____________________]                                             |
| iii) Période de l'événement [____] – [____] (approximation ( ))                               |
| iv) Pris connaissance le [____]                                                               |
| v)  Personnes concernées [__]  dont résidant au Québec [__]  (approximation ( ))              |
| vi) Mesures prises / prévues + dates [____________________]                                   |
| Rapport post-événement : causes · actions · mesures préventives        [Joindre] [Transmettre]|
+----------------------------------------------------------------------------------------------+
```

- **États** : brouillon, signalé, enquête, rapport transmis, clos; compléments datés au fil de l'enquête.
- **Accessibilité** : numérotation i–vi reprise du Contrat dans les libellés; minuteur « signalé il y a 17 min » en texte.

## CO-04 — Soutien technique

- **Objectif** : ouvrir et suivre une demande P1–P4, mesurer réponse et résolution (10.19).
- **Permission** : `soutien.demander` · **Story** : US-307.

```
+----------------------------------------------------------------------------------------------+
| Soutien                                                              [+ Nouvelle demande]     |
| N°     Priorité [▼]  Sujet                         Ouverte          Réponse    Résolution     |
| S-112  P1 Urgence    Solution inopérante           10:02            10:21 ✓    12:40 ✓ (2 h 38)|
| S-113  P3            Export CSV lent               09:15            —  (reste 9 h 50)  —       |
|----------------------------------------------------------------------------------------------|
| Nouvelle demande : Priorité proposée [▼ priorite-soutien]  (définitions affichées en aide)    |
| Description du problème [________________________________]  Pièce jointe [Choisir…]          |
+----------------------------------------------------------------------------------------------+
```

- **États** : délai dépassé (texte « dépassé de 25 min »); contestation de priorité (10.19.01).
- **Accessibilité** : délais restants en texte, mis à jour sans annonce intempestive (annonce à 15 min et au dépassement seulement).

---

# Soins à domicile (PROPOSITION — à confirmer par le Devis)

Tous les statuts, priorités, motifs et types affichés ci-dessous sont des valeurs de référentiel du
tenant; les exemples de libellés sont illustratifs.

## SAD-01 — Demandes de services et triage

- **Objectif** : recevoir, trier, prioriser les demandes; voir la liste d'attente.
- **Permission / module** : `demande.consulter`, `demande.trier`, `demande.decider` · `sad-demande` · **Story** : US-401.

```
+----------------------------------------------------------------------------------------------+
| [Aller au contenu]  Santé Québec Gaspésie                         Mme Accueil ▾  [Aide]      |
+----------------------+-----------------------------------------------------------------------+
| Demandes             | Demandes de services                              [+ Nouvelle demande]|
| Usagers              | État [▼ etat-demande-sad] Priorité [▼ priorite] Programme [▼] Équipe [▼]|
| Planification        |-----------------------------------------------------------------------|
| Tableau de bord      | Reçue       Usager             Source [réf]     Priorité  Délai   État |
|                      | 04-02 09:10 Gagnon, Lise       Centre hospitalier P1  ⚠ 2 j dépassé En triage|
|                      | 04-01 15:30 Roy, Marc          GMF              P3        reste 12 j En attente|
|                      | 03-29 11:00 Côté, Anne         Usager           P2        reste 4 j  Reçue |
+----------------------+-----------------------------------------------------------------------+
Fiche demande (page) : formulaire dynamique de la demande (TA-06) + actions = transitions permises
  [Passer en triage]  [Demander un complément]  [Accepter…]  [Refuser… (motif [▼ motif-refus])]
```

**Téléphone 390 px** : cartes (usager, priorité, délai, état); filtres dans un dialogue « Filtrer ».

- **États** : vide; demande incomplète (champs manquants listés); transition non permise = bouton absent.
- **Accessibilité** : le délai dépassé est un texte (« 2 jours dépassés »), l'icône ⚠ est décorative.

## SAD-02 — Dossier de l'usager

- **Objectif** : vue d'ensemble de l'usager; onglets selon modules actifs et permissions.
- **Permission** : `dossier.consulter` (portée équipe / relation de soins) · module `usager` · **Story** : US-402.

```
+----------------------------------------------------------------------------------------------+
| Usagers › Gagnon, Lise   NAM GAGL •••• 12  ·  84 ans  ·  Langue [réf]  ·  Intervenant pivot : |
| inf. Tremblay                                         Épisode SAD : ● Actif depuis 2027-02-10 |
| [Résumé] [Évaluations] [Plan] [Visites] [Notes] [Proches et milieu de vie] [Santé]* [Mesures]*|
|----------------------------------------------------------------------------------------------|
| Résumé                                                                                        |
| Prochaines visites      05-04 09:00 Visite à domicile — inf. Tremblay                         |
| Objectifs du plan       2 actifs · révision prévue le 2027-05-10                              |
| Dernières notes         05-02 Note évolutive — signée                                         |
| Alertes                 (module télésurveillance inactif : onglet absent)                     |
+----------------------------------------------------------------------------------------------+
* onglet présent seulement si le module est actif (dossier-sante, telesurveillance)
```

**Téléphone 390 px** : bandeau d'identité condensé; onglets défilants dans leur barre ou menu « Section ».

- **États** : doublon possible (bandeau « Dossier potentiellement en double — rapprocher » si permission);
  usager hors portée → page « Accès non autorisé » (refus journalisé), jamais un dossier vide trompeur.
- **Accessibilité** : NAM masqué avec bouton « Afficher le NAM » (accès journalisé); onglets ARIA.

## SAD-03 — Évaluation standardisée

- **Objectif** : saisir une évaluation versionnée et la signer.
- **Permission** : `evaluation.saisir`, `evaluation.signer` · module `sad-evaluation` · **Story** : US-403 (ADR-0010).

```
+----------------------------------------------------------------------------------------------+
| Gagnon, Lise › Évaluation initiale SAD (v3)          Brouillon · enregistré 10:42 automatiquement|
| Étapes : 1 Contexte ✓ · 2 Autonomie ◀ · 3 Environnement · 4 Synthèse                          |
|----------------------------------------------------------------------------------------------|
| 2. Autonomie                                                                                  |
| Aide à la mobilité (obligatoire)     [▼ aide-mobilite]                                       |
| Escaliers                            ( ) Seul  ( ) Avec aide  ( ) Incapable   [réf]          |
| Commentaire                          [__________________________________________]            |
|                                       [Précédent]  [Enregistrer]  [Suivant]                   |
| 4. Synthèse → [Signer l'évaluation]  (réauthentification requise)                             |
+----------------------------------------------------------------------------------------------+
```

- **États** : sauvegarde automatique annoncée discrètement; champ obligatoire manquant à la signature
  (résumé d'erreurs avec liens); évaluation signée en lecture seule avec version de formulaire affichée.
- **Accessibilité** : indicateur d'étapes = `<ol>` avec `aria-current="step"`; radios en `<fieldset>`.

## SAD-04 — Plan d'intervention (PI / PII / PSI)

- **Objectif** : élaborer et réviser objectifs, moyens, responsables et échéances.
- **Permission** : `plan.elaborer`, `plan.approuver` · module `sad-plan` · **Story** : US-404.

```
+----------------------------------------------------------------------------------------------+
| Gagnon, Lise › Plan d'intervention   Type [▼ type-plan]  Version 2 (en révision)  Révision le 2027-05-10|
|----------------------------------------------------------------------------------------------|
| Objectif 1  Maintenir à domicile en sécurité              État [▼ etat-objectif]              |
|   Moyen 1.1  Visites infirmières hebdomadaires   Responsable [▼ intervenant]  Échéance [____]  |
|   Moyen 1.2  Aide à l'hygiène 2×/sem.             Responsable [▼ service]     Échéance [____]  |
|                                                               [+ Moyen]                      |
| Objectif 2  Prévenir les chutes                                                               |
|                                                               [+ Objectif]                    |
| Participation de l'usager / du proche : [x] Présent  Consentement [▼ mode-consentement]       |
|                        [Comparer avec la version 1]  [Soumettre]  [Approuver] [Signer]         |
+----------------------------------------------------------------------------------------------+
```

- **États** : comparaison de versions (ajouts / retraits en texte, pas seulement en couleur); plan approuvé verrouillé.
- **Accessibilité** : objectifs = titres `<h3>`; boutons « + Moyen » libellés « Ajouter un moyen à l'objectif 1 ».

## SAD-05 — Planification / agenda

- **Objectif** : planifier, affecter, réaffecter des visites; détecter les conflits; gérer les récurrences.
- **Permission** : `visite.planifier`, `visite.reaffecter` · module `sad-planification` · **Story** : US-405.

```
+----------------------------------------------------------------------------------------------+
| Planification   Équipe [▼ unité]  Semaine du [2027-05-03]  ‹ ›   Vue ( ) Jour (o) Semaine ( ) Liste|
|----------------------------------------------------------------------------------------------|
| Intervenant      | Lun 03        | Mar 04          | Mer 05        | Jeu 06       | Ven 07     |
| inf. Tremblay    | 09:00 Gagnon  | 09:00 Roy       |               | 09:00 Gagnon |            |
|                  | 10:30 Côté    | ⚠ 10:00 Pelletier (chevauche) |  |              |            |
| ergo. Bouchard   |               | 13:00 Gagnon    | 14:00 Roy     |              |            |
|----------------------------------------------------------------------------------------------|
| Visites à planifier (7)   Gagnon — VAD hebdo · Roy — évaluation ergo · …    [Planifier…]      |
Dialogue « Planifier une visite »
  Usager [Gagnon, Lise]  Type [▼ type-intervention]  Intervenant [▼ intervenant (compétences)]
  Date [____] Heure [__:__]  Durée [45] min (défaut paramétré)  Récurrence [▼ type-recurrence]
  ⚠ Conflit : inf. Tremblay a déjà Pelletier 10:00–10:45      [Choisir un autre créneau] [Forcer…]
```

**Téléphone 390 px** : vue « Liste » par défaut (jour par jour), vue semaine indisponible sous 768 px.

- **États** : conflit (texte + motif obligatoire pour forcer); intervenant absent; visite annulée (motif [réf]).
- **Accessibilité** : la grille d'agenda est un `<table>` avec en-têtes de ligne et de colonne; chaque
  visite est un bouton dont le libellé complet est « Visite Gagnon, mardi 4 mai 9 h, inf. Tremblay ».
  Le déplacement par glisser-déposer a une alternative « Déplacer… » au clavier (2.5.7).

## SAD-06 — Tournée mobile (hors ligne)

- **Objectif** : consulter la tournée du jour et documenter sans réseau.
- **Permission** : `visite.realiser` · module `sad-terrain` · application Expo intervenant · **Stories** : US-406, US-407 (ADR-0012).

```
+--------------------------------------+
| Ma tournée — mar. 4 mai     ⦿ Hors ligne |
| Données au 06:58 · expirent à 20:00     |
|-----------------------------------------|
| 09:00  Gagnon, Lise                     |
|        12 rue de la Mer, Chandler       |
|        Visite à domicile        [Ouvrir]|
|-----------------------------------------|
| 10:00  Pelletier, Jean    ✓ Documentée  |
|        (en attente de synchronisation)  |
|-----------------------------------------|
| 11:30  Côté, Anne                       |
|-----------------------------------------|
| 3 éléments à synchroniser  [Synchroniser]|
+--------------------------------------+
Visite ouverte : [Arrivée] → formulaire de visite (même moteur, définitions versionnées en cache)
  → [Terminer]  · Motif de non-réalisation [▼ motif-non-realisation]
```

- **États** : hors ligne (bandeau texte permanent); synchronisation en cours / réussie / conflit
  (« Une autre version existe : réconciliation demandée au coordonnateur », rien n'est écrasé);
  paquet expiré (données masquées, demande de reconnexion); appareil verrouillé.
- **Accessibilité** : cibles ≥ 44 px; tailles de police dynamiques respectées; lecteurs d'écran
  VoiceOver / TalkBack : état de synchronisation annoncé à son changement.

## SAD-07 — Note évolutive et cosignature

- **Objectif** : rédiger, signer, faire cosigner, corriger une note; verrouillage après délai paramétré.
- **Permission** : `note.rediger`, `note.signer`, `note.cosigner`, `note.corriger` · module `sad-notes` · **Story** : US-408.

```
+----------------------------------------------------------------------------------------------+
| Gagnon, Lise › Note du 2027-05-04 (visite 09:00)                État [réf] : Signée — à cosigner|
|----------------------------------------------------------------------------------------------|
| Rédigée par : aux. Pelletier (préposée) · signée le 2027-05-04 10:02                          |
| Cosignature requise (type d'intervention « Soins d'hygiène » : requiert_cosignature = oui)     |
| [Texte de la note .......................................................................]   |
|                                                                                               |
| Verrouillage automatique dans 21 h (paramètre note.delai-verrouillage = 24 h)                 |
|                                  [Cosigner] (inf. Tremblay)   [Demander une correction]        |
| Historique : v1 rédigée 09:58 · v1 signée 10:02 · correction v2 (motif [réf]) …               |
+----------------------------------------------------------------------------------------------+
```

- **États** : brouillon, signée, cosignée, corrigée (l'original reste lisible, motif obligatoire), verrouillée.
- **Accessibilité** : signature = action explicite avec confirmation et réauthentification; historique en `<ol>`.

## SAD-08 — Tableau de bord SAD

- **Objectif** : suivre liste d'attente, délais de prise en charge, visites réalisées/non réalisées, charge.
- **Permission** : `indicateur.consulter` · module `tableaux-bord` · **Story** : US-413.

```
+----------------------------------------------------------------------------------------------+
| Tableau de bord   Période [▼ periode]  Équipe [▼ unité]  Programme [▼ programme]              |
|----------------------------------------------------------------------------------------------|
| En attente : 37      Délai médian de prise en charge : 9 j      Visites réalisées : 412 / 455 |
| (dont 6 hors délai)  (cible P2 : 7 j)                          (43 non réalisées)            |
|----------------------------------------------------------------------------------------------|
| Attente par priorité (barres)          | Visites par semaine (courbe)                          |
| P1 ██ 2                                 |   ⋰⋱⋰                                                  |
| P2 ██████ 9                             |                                                        |
| P3 ████████████ 26                      |   [Voir le tableau de données]                         |
+----------------------------------------------------------------------------------------------+
```

**Téléphone 390 px** : tuiles empilées, graphiques pleine largeur avec tableau de données repliable.

- **Composants** : indicateurs issus du catalogue de mesures (définitions = attributs, ex.
  `compte_dans_liste_attente`, `compte_comme_realisee`), aucun calcul codé sur des libellés.
- **États** : aucune donnée sur la période; module source inactif (tuile remplacée par une mention).
- **Accessibilité** : chaque graphique a un titre, un résumé textuel et un tableau équivalent; séries
  distinguées par motif et libellé direct, pas seulement par couleur; contraste des barres ≥ 3:1.
