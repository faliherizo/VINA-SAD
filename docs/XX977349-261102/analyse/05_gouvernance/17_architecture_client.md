# Architecture client : prérequis, bureautique, Evergreen, composants et matrice fonctionnelle

> Livrable documentaire du Devis, critères **23.2** (configurations minimales et recommandées),
> **23.3** (compatibilité bureautique), **23.4** (politique Evergreen), **23.11** (composants à
> installer), **23.12** (fonctions par canal, appareil et mode connecté ou hors ligne) et **23.6**
> (fonctions absentes ou différentes selon le type d'appareil, § 5.1). Révision 2026-11-24. Complète la [fiche réseau](../02_architecture/11_fiche_reseau_et_securite_des_postes.md)
> (23.5, 23.10). Les versions minimales qui ne figurent pas dans le dépôt ne sont pas inscrites : elles
> sont « à confirmer » (§ 6). L'application mobile porte, pour le rôle intervenant, la **tournée hors ligne**
> (lot F, ADR-0050, ADR-0118). Révision du 2026-11-25 : canal `msedge`, mesure de bande passante, tournée.

| Critère | Section | Preuve dans le dépôt |
|---|---|---|
| 23.2 Prérequis des postes, mobiles et tablettes | § 1 | `telesoin-ui/e2e/librairie/mise-en-page.ts` (huit largeurs de 320 à 1680 px), `playwright.config.ts` (Chrome, `fr-CA`), `telesoin-mobile/app.json` (iOS avec tablette, Android, deux orientations — ADR-0085), `11_fiche_reseau` §§ 3, 8 |
| 23.3 Documents bureautiques | § 2 | `infrastructure/web/ExtractionController` (CSV, XLSX par Apache POI, PDF par OpenPDF, JSON), `infrastructure/donnees/AttestationEnPdf`, `DescriptionDuPaquet` (conventions CSV et JSON Lines), `RedactionCsvDuJournal` (séparateur `;`), échange CSV des référentiels |
| 23.4 Evergreen Windows et Edge | § 3 | `playwright.config.ts` (canal `chrome`, moteur Chromium); axe-core et mise en page à chaque scénario (`e2e/librairie/accessibilite.ts`, `mise-en-page.ts`); Dependabot (`.github/dependabot.yml`) |
| 23.11 Composants installés sur les postes | § 4 | `telesoin-ui/politique-contenu.conf` (CSP, origine propre), `11_fiche_reseau` § 10; `app.json` (permissions Android, `blockedPermissions`) |
| 23.6 Fonctions différentes selon l'appareil et l'orientation | § 5.1 | `telesoin-mobile/src/mise-en-page/disposition.ts` et ses essais; `telesoin-ui/e2e/mobile-natif/orientation-mobile.spec.ts`; `e2e/scenarios/mise-en-page.spec.ts` (téléphone couché 844 × 390, tablette couchée 1024 × 768); ADR-0085 |
| 23.12 Matrice canal × appareil × connecté / hors ligne | § 5 | `docs/documentation-utilisateur/guide-du-formateur.md` (écrans par module et par canal, tirés de `ConfigurationNavigation`); `telesoin-mobile/src/services/file-envoi.ts`; ADR-0008 (navigation calculée par le serveur) |

---

## 1. Prérequis des postes et appareils (23.2)

| Élément | Minimal | Recommandé | Source / remarque |
|---|---|---|---|
| Poste (Windows ou autre) | Navigateur moderne fondé sur Chromium, à jour | Microsoft Edge Chromium à jour | Aucune liste `browserslist` propre : la liste par défaut d'Angular 21 s'applique. Seul Chrome est exercé par les essais; Edge : § 3 |
| Largeur d'écran | 320 px | 1280 px et plus pour les écrans de gestion | Mise en page vérifiée à 320, 390, 430, 600, 768, 1024, 1280 et 1680 px, et téléphone couché 844 × 390 (débordement, chevauchement, alignement, cibles) |
| Tablette | Navigateur à jour; ou application mobile de l'usager sur iPad (`supportsTablet`) | — | Les deux orientations sont prises en charge, web comme application (ADR-0085, § 5.1) |
| Téléphone — usager | Application VINA TÉLÉSOIN (iOS, Android) ou navigateur | Application | Versions minimales d'iOS et d'Android **à confirmer** selon le SDK Expo 57 (Q-23.2) |
| Téléphone — intervenant | Application VINA TÉLÉSOIN, rôle intervenant (tournée hors ligne), ou navigateur | Application | Mêmes versions minimales que l'usager, **à confirmer** (Q-23.2) |
| Réseau | HTTPS 443 sortant | WebSocket autorisé par le mandataire (immédiateté) | Fiche réseau §§ 3, 6 |
| Bande passante | Premier chargement de l'interface web : **151 Kio** (gzip; 133 Kio brotli), soit ≈ 3,1 s à 400 kbit/s, 0,8 s à 1,5 Mbit/s; application entière, tous écrans chargés : 1 251 Kio gzip | 1,5 Mbit/s et plus | Mesure reproductible du 2026-11-25 sur la construction de production : `npm run build && npm run mesurer:bande-passante` (`outils/mesurer-bande-passante.mjs`). Hors mesure : échanges avec l'API pendant l'usage, latence, média des appels (fiche réseau § 8) |
| Caméra et micro | Requis pour les appels audio et vidéo, **web seulement** | Casque | Autorisation standard du navigateur au moment de l'appel; l'application mobile bloque caméra et micro (`blockedPermissions`) |
| Notifications | Dans l'application seulement | — | Aucune notification poussée (fiche réseau § 7); courriel facultatif, sans contenu clinique |
| Impression | Lecteur PDF du poste | — | Documents PDF générés (§ 2); aucune impression propre à l'application |
| Accessibilité | Lecteurs d'écran et navigation au clavier pris en charge par le navigateur | — | Cible WCAG 2.2 AA et SGQRI 008 3.0; axe-core à chaque scénario; cibles de 44 px (`telesoin/README.md` § 5). Contrôles visuels généraux de chaque écran de la navigation, aux largeurs 390, 768, 1280 et 1680 px, en thème clair et sombre (ADR-0146, `e2e/scenarios/espacements-et-focus.spec.ts`) : aucun contrôle collé à un autre à moins de 8 px ni bouton collé à un libellé, un titre ou au bord de sa boîte; exception d'espacement de 2.5.8; focus visible, contrasté à 3:1, ni rogné ni masqué (2.4.7, 2.4.11); limites des champs et boutons à 3:1 (1.4.11); texte espacé (1.4.12) et redistribution à 320 px (1.4.10); axe-core `wcag22aa` dans les deux thèmes. Mobile : mêmes écarts (8 points) et cibles de 44 points, sur le rendu web d'Expo et la hiérarchie native lue par Maestro |

---

## 2. Compatibilité bureautique (23.3)

La solution **génère** des documents; elle n'ouvre ni ne modifie de document bureautique dans la
suite de l'organisme. Aucun complément bureautique n'est requis.

| Fonction | Format | Produit par | Ouverture prévue | Limitation connue |
|---|---|---|---|---|
| Extraction des données d'évaluation | XLSX (Office Open XML) | `ExtractionController` (Apache POI) | Excel | Compatibilité à vérifier sur la version Microsoft 365 de l'organisme (Q-23.3) |
| Extraction des données d'évaluation | CSV UTF-8, PDF, JSON | `ExtractionController` | Excel, lecteur PDF | — |
| Rapports et vues | CSV | `RapportController`, `VuesDeRapportController` | Excel | — |
| Journal des accès (export) | CSV, séparateur `;` (tableur français) | `RedactionCsvDuJournal` | Excel | — |
| Référentiels (export et import) | CSV, séparateur déduit à l'import; formules neutralisées puis restaurées | `EchangeDesReferentielsController` | Excel, aller-retour | — |
| Export complet et paquet de fin de contrat | ZIP : CSV UTF-8 **sans BOM**, séparateur virgule (RFC 4180), JSON Lines, dictionnaire | `ProducteurDePaquetZip`, `DescriptionDuPaquet` | Outils de données; Excel par importation | Un CSV sans BOM ouvert par double-clic dans Excel peut mal afficher les accents : passer par l'importation de données (à vérifier, Q-23.3) |
| Attestation de destruction | PDF | `AttestationEnPdf` (OpenPDF) | Lecteur PDF | — |
| Inventaire de l'IA | JSON | `GouvernanceIaController` | Outil de lecture JSON | Mise en forme pour lecture humaine : [15](15_declaration_de_l_intelligence_artificielle.md) |

---

## 3. Politique Evergreen (23.4)

| Élément | Politique |
|---|---|
| Portée | Versions de Windows et de Microsoft Edge Chromium activement soutenues par Microsoft et déployées par l'organisme; navigateurs et systèmes mobiles du § 1 |
| Principe | La solution n'exige ni version figée, ni mode de compatibilité, ni composant installé : elle suit le navigateur à jour |
| Qualification d'une nouvelle version | Exécution de la suite de bout en bout (scénarios, accessibilité axe-core, mise en page à huit largeurs) sur la nouvelle version; anomalies au processus de changement ([05](05_processus_de_changement.md)) |
| Edge | Projet Playwright `msedge` (`npm run e2e:msedge` : mise en page et navigation), **créé seulement si Edge est installé** sur le poste (ou `E2E_EDGE=1`) : ailleurs il n'existe pas, plutôt que de passer sans avoir tourné. Edge est **absent** du poste de développement : ces essais n'ont pas encore été exécutés dans Edge |
| Versions préliminaires | Qualification sur les canaux bêta d'Edge avant leur diffusion générale : proposée, non outillée |
| Dépendances du client | Mises à jour suivies par Dependabot (npm, interface et mobile) |
| Délais habituels de prise en charge | *À fixer* (Q-23.4) |
| Limitations temporaires connues | Aucune connue à ce jour; elles seront publiées par note de version (ADR-0038) |

---

## 4. Composants à installer sur les postes et appareils (23.11)

| Canal | Composant installé | Déploiement administré | Droits administratifs |
|---|---|---|---|
| Web (poste, tablette, téléphone) | **Aucun** : ni extension, ni module, ni agent, ni certificat, ni pilote, ni complément bureautique (fiche réseau § 10; CSP à origine propre) | Sans objet | Aucun |
| Application mobile de l'usager | L'application VINA TÉLÉSOIN (`ca.vinaitsolution.telesoin`), distribuée par les magasins d'applications (construction EAS, canaux `essai` et `production`) | Par les magasins, ou poussée par la console MDM de l'organisme (magasin géré); configuration gérée et effacement sélectif : § 4.1 (ADR-0129); MDM retenu **à confirmer** (23.8) | Aucun |
| Application mobile de l'intervenant | La même application VINA TÉLÉSOIN, ouverte au rôle intervenant (onglets « Tournée » et « Compte ») | Idem, § 4.1 | Aucun |

Permissions demandées par l'application mobile : photothèque (photo de profil, ré-encodée, métadonnées de lieu
effacées) et, depuis l'ADR-0103, localisation **pendant l'utilisation** pour la confirmation géolocalisée d'une visite
(relevée une fois, à la demande; seuls le constat et la distance arrondie sont conservés); localisation en
arrière-plan, micro et caméra **bloqués** (`app.json`).

### 4.1 Gestion par MDM : capacités supportées (23.8, ADR-0129)

L'application suit les deux standards que toutes les consoles MDM courantes (Microsoft Intune, Workspace ONE, Jamf,
IBM MaaS360, Google Endpoint Management) savent pousser : **AppConfig** sur iOS (dictionnaire
`com.apple.configuration.managed` dans `NSUserDefaults`) et **Managed Configurations** sur Android (restrictions
d'application, déclarées par `res/xml/app_restrictions.xml`, que le plugin `plugins/configuration-geree.js` produit à la
construction). Aucun SDK propriétaire n'est intégré : le MDM de l'organisme n'est pas connu (question 23.8).

| Capacité | Ce que l'application offre | Ce qui relève de l'organisme ou reste externe |
|---|---|---|
| Déploiement administré | Application publiée aux magasins (EAS); assignable comme application gérée par Apple Business Manager (Apps et livres) et Managed Google Play, ou en application privée construite pour l'organisme | Inscription des appareils, assignation aux groupes; démonstration sur appareil inscrit ⛔ |
| Configuration | Clés gérées `racineApi` (https seulement), `etablissement`, `ordreDEffacement`; la valeur gérée **prime** sur la saisie locale; une valeur invalide est écartée et dite à l'écran de connexion; relue à chaque retour au premier plan | Valeurs propres à l'organisme |
| Mise à jour | Nouvelles versions par les magasins (ou la console, qui pousse la version publiée); aucune mise à jour de code hors magasin (pas d'`expo-updates`) | Politique de mise à jour forcée de la console |
| Retrait | Le retrait de l'application gérée supprime son bac à sable (coffres chiffrés, file des saisies, session); sur iOS, la clé restée au trousseau (`WHEN_UNLOCKED_THIS_DEVICE_ONLY`) n'ouvre plus rien, le texte chiffré étant parti avec l'application | — |
| Effacement sélectif | Une valeur nouvelle de `ordreDEffacement` efface la tournée, les saisies en attente, les mesures, leurs clés et la session, sans désinstaller; appliquée une fois, reprise si incomplète. Aussi : effacement à la révocation par le serveur, à la déconnexion, à l'échéance (ADR-0050, ADR-0118) | Effacement sélectif propre à Intune App Protection (MAM) ⛔ |
| Séparation des données organisationnelles | Données de l'organisation seulement dans le bac à sable de l'application, chiffrées (AES-GCM, clé au trousseau); rien n'est écrit en stockage partagé; `etablissement` géré : un compte d'un autre établissement est refusé, et une session gardée qui ne correspond plus est effacée | Restrictions copier-coller, capture d'écran, ouverture dans des applications non gérées (Intune App Protection Policies, App SDK) ⛔ |

**Exemple — iOS AppConfig** (fichier de configuration d'application, Intune « Paramètres de configuration », format
XML; même dictionnaire pour Workspace ONE ou Jamf) :

```xml
<dict>
  <key>racineApi</key>
  <string>https://telesoin.cisss-exemple.gouv.qc.ca</string>
  <key>etablissement</key>
  <string>CISSS-EXEMPLE</string>
  <key>ordreDEffacement</key>
  <string>2026-11-26-appareil-perdu-0042</string>
</dict>
```

**Exemple — Android Managed Configurations** (Intune : stratégie de configuration d'application, appareils gérés,
format « concepteur de configuration »; les clés sont lues du magasin géré) :

| Clé de configuration | Type | Valeur |
|---|---|---|
| `racineApi` | Chaîne | `https://telesoin.cisss-exemple.gouv.qc.ca` |
| `etablissement` | Chaîne | `CISSS-EXEMPLE` |
| `ordreDEffacement` | Chaîne | `2026-11-26-appareil-perdu-0042` |

Pour effacer un appareil, l'administrateur change `ordreDEffacement` (n'importe quelle valeur nouvelle, une ligne,
128 caractères au plus) pour cet appareil ou ce groupe; l'application l'applique à la prochaine ouverture ou au retour
au premier plan. Valeurs, noms d'hôte et codes ci-dessus sont des exemples, non ceux de l'organisme.

---

## 5. Matrice fonctionnelle : canal × appareil × mode (23.12)

Les écrans proviennent du guide du formateur (tiré de la navigation servie). **Web** = navigateur sur
poste, tablette ou téléphone (mise en page vérifiée de 320 à 1680 px). **Mobile** = application de
l'usager. **Hors ligne** = disponible sans réseau.

| Module | Web — poste | Web — tablette, téléphone | Mobile (usager) | Hors ligne |
|---|:-:|:-:|:-:|---|
| Espace usager (mon suivi, personnes accompagnées) | ✔ | ✔ | — | ✘ |
| Communication et rappels (messagerie, appels, horaire des rappels) | ✔ (appels compris) | ✔ (appels si caméra et micro) | Messages ✔, appels ✘ | ✘ |
| Télésurveillance (tableau de bord, cohorte, tâches, protocoles) | ✔ | ✔ | Mes mesures ✔ | **Mobile : saisie des mesures mise en file chiffrée, envoyée au retour du réseau avec l'heure réelle de prise** (`local/file-des-mesures.ts`, ADR-0118) |
| Tournée de l'intervenant (horaire, fiches, consignes, plans, formulaires, confirmation avec preuve, notes) | Agenda ✔ | Agenda ✔ | ✔ (rôle intervenant) | **Mobile : tout, chiffré au coffre, synchronisé au retour du réseau** (ADR-0050, ADR-0118); formulaires à calculs, sections, conditions et validations croisées compris (ADR-0140); un formulaire prérempli du dossier aussi, avec les seules valeurs que ses questions déclarent (ADR-0143) |
| Usagers, rattachements, consentements | ✔ | ✔ | — | ✘ |
| Dossier de santé, plans, signatures | ✔ | ✔ | Ma santé ✔ | ✘ |
| Demandes de services, listes d'attente | ✔ | ✔ | — | ✘ |
| Horaires, planification, agenda | ✔ | ✔ | — | ✘ |
| Partenaires, mandats, portail partenaire | ✔ | ✔ | — | ✘ |
| Services rendus, charges | ✔ | ✔ | — | ✘ |
| Organisation, référentiels, paramètres, rôles, règles | ✔ | ✔ | — | ✘ |
| Questionnaires | ✔ | ✔ | ✔ | ✘ |
| Objets connectés, parc | ✔ | ✔ | — | ✘ (une passerelle d'appareil retransmet son tampon au retour du réseau : `IngestionController`) |
| Socle (journal, utilisation, gouvernance de l'IA, sécurité, données, destruction, soutien, nouveautés) | ✔ | ✔ | — | ✘ |
| Rapports, dictionnaire, extraction | ✔ | ✔ | — | ✘ |
| Conservation, modèles de paramétrage | ✔ | ✔ | — | ✘ |
| Contenu éducatif | — | — | Mes fiches ✔ | ✘ |
| Mon compte, mode d'emploi, assistant | ✔ | ✔ | ✔ | ✘ |

### 5.1 Fonctions absentes ou différentes selon le type d'appareil (23.6)

Orientation : **portrait et paysage** sur tous les canaux. Le web est vérifié de 320 à 1680 px de
large, dont le téléphone couché (844 × 390) et la tablette couchée (1024 × 768); l'application de
l'usager à 390 × 844, 844 × 390, 568 × 320 et 1180 × 820 (rendu web d'Expo). Aucune version minimale
d'iOS ou d'Android n'est inscrite ici : Q-23.2.

| Fonction | Poste (web) | Tablette (web) | Téléphone (web) | Application de l'usager (téléphone, tablette) |
|---|---|---|---|---|
| Écrans de gestion et de suivi clinique (tableau de bord, cohorte, dossier, agenda, partenaires, socle) | ✔ | ✔ | ✔, tableaux larges défilant dans leur cadre, menus repliés | **Absents** : l'application ne s'adresse qu'à l'usager, au proche et à la tournée de l'intervenant |
| Appels audio et vidéo | ✔ | ✔ si caméra et micro | ✔ si caméra et micro | **Absents** : caméra et micro bloqués; l'appel entrant est annoncé, avec l'invitation à répondre depuis une tablette ou un ordinateur |
| Mesures, questionnaires, messages, ma santé, fiches, mon compte | ✔ (espace usager) | ✔ | ✔ | ✔ |
| Saisie des mesures hors réseau | ✘ | ✘ | ✘ | ✔ (file d'envoi, heure réelle de prise conservée) |
| Tournée de l'intervenant hors ligne | ✘ | ✘ | ✘ | ✔ pour le rôle intervenant (deux onglets : tournée, compte) |
| Photo de profil | ✔ | ✔ | ✔ | ✔ (photothèque seulement, pas d'appareil photo) |
| Connexion institutionnelle | ✔ | ✔ | ✔ | ✘ (ADR-0025; sans effet pour l'usager et le proche) |
| Navigation entre écrans | Menu en tête | Menu en tête | Menu replié | Barre d'onglets **en bas** debout et sur tablette; **sur le côté droit** d'un téléphone couché (défilante sur le plus petit) |
| Disposition du contenu | Pleine largeur | Pleine largeur | Une colonne | Une colonne bornée à 720 points; **deux colonnes** pour « Ma santé » sur tablette couchée |
| Assistant (IA) | ✔ si le module est offert | ✔ | ✔ | ✔, dans la messagerie, si le module est offert |

Ce qui ne change **pas** selon l'appareil ou l'orientation : les fonctions offertes à un rôle (elles
viennent du serveur, ADR-0008), les cibles tactiles (44 px au moins, 56 points dans l'application),
l'ordre de lecture et de tabulation.

### Limitations déclarées (fonctions obligatoires du Devis)

1. **Aucun mode hors ligne sur le web** (aucun *service worker*).
2. ~~Aucune application de l'intervenant~~ : la tournée hors ligne de l'intervenant existe dans l'application
   mobile (lot F, ADR-0050, ADR-0078, ADR-0118) — horaire, fiches, consignes, plans, formulaires simples,
   confirmation (avec preuve), notes, chiffrées et effacées à l'échéance, à la déconnexion ou à la révocation.
   Depuis l'ADR-0129, l'effacement sélectif se commande aussi par la console MDM (§ 4.1), et les dates et choix
   multiples se remplissent hors ligne; depuis ADR-0140, calculs, sections répétées, conditions, validations croisées
   et règle d'applicabilité aussi (langage d'expressions évalué sur l'appareil, vecteurs de conformité communs avec
   le serveur); depuis ADR-0143, un formulaire prérempli d'une donnée du dossier aussi, avec les seules valeurs que
   ses questions déclarent, datées et recomparées au retour du réseau.
3. **Pas d'appel audio ou vidéo dans l'application mobile** (caméra et micro bloqués); par le
   navigateur du téléphone, oui.
4. ~~Application mobile en portrait seulement~~ : levée le 2026-11-24 (ADR-0085); les différences
   qui demeurent selon l'appareil sont au § 5.1.
5. **Connexion institutionnelle absente de l'application mobile** (ADR-0025) : sans effet pour les
   usagers et les proches, qui n'ont pas d'identité institutionnelle.

---

## 6. Points à fixer

| Réf. | Point | Qui |
|---|---|---|
| Q-23.2 | Versions minimales d'iOS et d'Android à déclarer (selon le SDK Expo 57) et parc d'appareils de l'organisme | Soumissionnaire (versions), organisme (parc) |
| Q-23.3 | Version de Microsoft 365 déployée; vérifier l'ouverture du XLSX et des CSV sans BOM | Organisme, puis soumissionnaire |
| Q-23.4 | Délais habituels de qualification d'une nouvelle version de Windows ou d'Edge; canal `msedge` à ajouter aux essais | Soumissionnaire |
