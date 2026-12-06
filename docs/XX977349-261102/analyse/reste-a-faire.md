# Ce qui reste à faire — configuration, déploiement, application mobile

- **Date** : 2026-12-05 · branche `develop` après `95ac3a1e` (US-588)
- **Objet** : la liste de ce qui sépare la solution d'une mise en service, **classée par qui peut agir**. Le code
  ne bloque plus rien de ce qui suit : chaque point attend un compte, une décision, une valeur ou une signature.
- **Sources** : matrice [`01_analyse/10_exigences_du_devis.md`](01_analyse/10_exigences_du_devis.md),
  [`dependances-externes-pour-finaliser.md`](dependances-externes-pour-finaliser.md) (détail E-xx et D-xx),
  registre [`questions/questions_issues_de_la_realisation.md`](questions/questions_issues_de_la_realisation.md),
  guides [`docs/deploiement/`](../../deploiement/), [`telesoin-mobile/README.md`](../../../telesoin/telesoin-mobile/README.md).

## 0. Où en est-on

| Grille | Critères | ✅ | 🟡 | ❌ | 📄 | 🏗️ |
|---|---:|---:|---:|---:|---:|---:|
| Fonctionnelle (1 à 12) | 70 | 43 | 27 | 0 | 0 | 0 |
| Technologique (13 à 23) | 111 | 24 | 79 | 0 | 2 | 6 |
| **Total** | **181** | **67** | **106** | **0** | **2** | **6** |

Aucun critère absent. Les 🟡 ont presque tous un comportement de base livré et attendent une dépendance externe
(section 5) ; la colonne « Reste » de la matrice dit, critère par critère, ce qui manque.

**Chaîne de livraison** (GitHub, « Livraison par paliers ») : construction, essais unitaires, BDD, intégration
(3 tranches), Karma et porte de couverture **verts** sur `develop`. La **porte de sécurité** tourne avec la clé NVD
(point 1.1, fait). Sur 95ac3a1e, la **porte de sécurité** et les **images** sont vertes (C-2026-008 à
C-2026-010). Le **palier dev** échoue faute des variables `AZURE_*` du dépôt (⛔ § 3.2 : rien n'est provisionné).

## 1. À faire maintenant — par le propriétaire du dépôt, sans attendre personne

| # | Action | Pourquoi | Comment |
|---|---|---|---|
| 1.1 | ✅ **Fait le 2026-12-04** — **Clé API NVD** dans les secrets GitHub (`NVD_API_KEY`) | Sans clé, Dependency-Check télécharge la base NVD au débit bridé et dépasse les 60 min du job : porte de sécurité annulée, aucun déploiement | Demande gratuite sur nvd.nist.gov (*Request an API key*), puis *Settings → Secrets and variables → Actions → New repository secret*. Relancer : `gh run rerun <id> --failed` |
| 1.2 | **Protection des branches** `develop` et `main` (aujourd'hui : aucune) | Rendre obligatoires les vérifications de la chaîne avant fusion | *Settings → Branches* : exiger les jobs « Construction et essais », « Porte de couverture », « Porte de sécurité », « Qualité de la chaîne »; interdire la poussée forcée |
| 1.3 | **Mode de déploiement OVH** (démonstration) à choisir | La chaîne sait déployer sur OVH (`cible: ovh`, ADR-0133) mais attend ses variables; le déploiement manuel reste possible | Soit renseigner les variables `TELESOIN_OVH_*` et le secret `TELESOIN_OVH_CLE_SSH` de l'environnement GitHub (voir § 3.1), soit déployer à la main (`deploiement/repeter-ovh.sh` d'abord) |
| 1.4 | **Compte Expo (EAS)** et `eas init` | `app.json` porte `extra.eas.projectId = "à-renseigner-par-eas-init"` : toute construction EAS échoue tant qu'il y est | Voir § 4.2 |
| 1.5 | **Preuve du correctif 242 en soirée** | La migration 242 (modules d'origine en vigueur dès l'installation) corrige un échec qui n'apparaît qu'entre 19 h et minuit, heure de Québec | Pousser sur `develop` dans cette fenêtre, ou relancer une exécution le soir, et vérifier « essais d'intégration » et « scénarios BDD » |

## 2. Configuration

### 2.1 Variables d'environnement de l'API et de la composition

Le modèle complet est [`telesoin/.env.exemple`](../../../telesoin/.env.exemple) (75 variables, commentées); le
guide OVH § 7 dit comment produire les secrets **sur le serveur**, sans jamais les afficher. Sur Azure, les mêmes
valeurs vivent au Key Vault ([`07-secrets-et-configuration-entra-id.md`](../../deploiement/07-secrets-et-configuration-entra-id.md) § 4).

| Groupe | Variables | Valeur attendue de qui |
|---|---|---|
| Base de données | `TELESOIN_BD_*` (propriétaire et compte d'exécution distincts) | Générées au déploiement |
| Contextes Liquibase | `TELESOIN_CONTEXTES_BD` : `production` en production, vide ou `demo` en démonstration | Exploitation — **jamais** `demo` en production (données fictives) |
| Exploitant initial | `TELESOIN_EXPLOITANT_*` (mot de passe provisoire, changé à la première connexion) | Exploitation |
| Nom public, TLS | `TELESOIN_TLS_HOTE_PUBLIC`, `TELESOIN_RELAIS_*`, `TELESOIN_PORT_HTTPS` | Soumissionnaire (E-13 : noms et certificats réels) |
| Visio (média) | `TELESOIN_MEDIA_*` (TURN sur 443 exigé) | Exploitation |
| Antivirus | `TELESOIN_ANTIVIRUS_CLAMAV_*`, `TELESOIN_ANTIVIRUS_SI_NON_ANALYSE` (`REFUSER` ou `ACCEPTER_EN_LE_SIGNALANT`) | Organisme (D-11 : produit retenu, règle du non-analysé) |
| Cartographie | `TELESOIN_FOND_DE_CARTE`, `TELESOIN_TUILES_ORIGINE`, `TELESOIN_ROUTES_*` | Soumissionnaire (E-11 : extrait de la région complète, hébergement canadien) |
| API d'échange externe | `TELESOIN_API_EXTERNE_EMETTEUR`, `…_AUDIENCE`, `…_CLES` — sans émetteur, tout jeton est refusé | Organisme (E-05) |
| Supervision | `TELESOIN_SUPERVISION_JETON`, `TELESOIN_ALERTMANAGER_JETON`, `TELESOIN_GRAFANA_MOT_DE_PASSE` | Exploitation |
| Sauvegardes, coffre, clés | `TELESOIN_SAUVEGARDE_*`, `TELESOIN_COFFRE_*`, `TELESOIN_CLES_*`, `TELESOIN_DOCUMENTS_*` | Exploitation; sur Azure : Blob, Key Vault (E-12) |
| Notifications mobiles | `TELESOIN_NOTIFICATIONS_EXPO_ADRESSE` | Exploitation, après E-16 (identifiants APNs/FCM) |
| Plusieurs instances de l'API (17.5) | `TELESOIN_TEMPSREEL_COURTIER_*` : renseigné, il partage diffusions **et présence** (ADR-0131, ADR-0191); `TELESOIN_TEMPSREEL_PRESENCE_VALIDITE` (défaut `PT60S`) et `…_PRESENCE_RENOUVELLEMENT_MS` (défaut `20000`) n'ont pas à changer | Exploitation |

### 2.2 Paramètres d'établissement (écran « Paramètres », sans redéploiement)

Livrés **éteints ou vides par défaut** : chaque établissement les règle à sa mise en service.

| Module | Paramètres | Effet tant qu'ils ne sont pas réglés |
|---|---|---|
| `conservation` | `archivageDureeMois`, `archivageConservationPermanente`, `archivageLieu`, `archivageDestination` (ADR-0138) | Tout archivage refusé (refus `archivage-incomplet`) |
| `rapports` | `accesEnLectureAnalytique`, `fluxODataAnalytique`, `constructeurDeRapports` (D-08, ADR-0098) | Exploitation autonome des données éteinte |
| Mécanismes de confirmation | lesquels activer, pour quels profils, tolérance de géolocalisation (D-06, ADR-0103) | Confirmation par l'intervenant seulement |
| Signature | fournisseur (`interne` ou VinaSign), signature personnelle exigée ou non (D-04, ADR-0126) | Sceau interne de la plateforme |
| `plateforme` | `fuseauHoraire` (DYN-05) | Fuseau de la plateforme (`America/Toronto`) |
| Planification | seuil de transfert par type d'absence (`seuilDeTransfertJours`, défaut 5), règles de travail, compétences et échéances (US-582 à US-585) | Valeurs de départ |

**Jours fériés du contrat** (calcul des délais en jours ouvrables, 14.1 et 14.8) : administrés à l'écran
« Jours fériés du contrat » par l'exploitation depuis le 2026-12-05 (ADR-0192, US-588), sans redéploiement; la
liste de départ porte les jours fériés du Québec 2026-2027. Reste à y reporter la liste officielle du contrat
quand l'organisme l'aura fournie (Q-14.1).

## 3. Déploiement

### 3.1 OVH — développement et démonstration (Beauharnois)

- **État** : la démonstration répond sur `https://telesoin.vinaitsolution.com` (API derrière authentification).
- **Guide** : [`01-ovh-vps.md`](../../deploiement/01-ovh-vps.md) (serveur, réseau, `.env`, composition, nginx,
  certificats, co-hébergement).
- **Règles** : répéter d'abord (`telesoin/deploiement/repeter-ovh.sh`); `pg_dump` avant toute migration; jamais
  `docker compose down -v`; secrets générés sur le serveur et jamais affichés; recharger nginx par
  `docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload`.
- **Par la chaîne** (au choix, point 1.3) : environnement GitHub du palier avec `TELESOIN_OVH_HOTE`,
  `TELESOIN_OVH_UTILISATEUR`, `TELESOIN_OVH_PORT`, `TELESOIN_OVH_RACINE`, `TELESOIN_OVH_PROJET`,
  `TELESOIN_OVH_NGINX`, `TELESOIN_OVH_KNOWN_HOSTS` (variables) et `TELESOIN_OVH_CLE_SSH` (secret).
- **Surcharges de démonstration** (facultatives, ports sur la boucle locale seulement) :
  `docker-compose.courriel.yml` (Mailpit : le canal « courriel » des notifications et invitations, sans rien relayer
  vers Internet), `docker-compose.bi.yml` (Metabase sur les vues analytiques, ADR-0139),
  `docker-compose.dossier-clinique.yml` (HAPI FHIR chargé des identités fictives : l'inscription puise dans un vrai
  serveur FHIR), `docker-compose.banc-hl7.yml` (flux ADT ouvert au banc VINA HL7),
  `docker-compose.index-patient.yml` (VINA Index patient : l'inscription interroge un vrai index par `QBP^Q22`;
  image à construire depuis `~/project/vina-index-patient`, mot de passe `TELESOIN_INDEX_PATIENT_BD_MOTDEPASSE`
  dans `.env`), `docker-compose.poussee.yml` (VINA Poussée en mode banc : le canal mobile livre et relit ses reçus
  sans rien envoyer à Apple ni à Google; image depuis `~/project/vina-poussee`, jeton `TELESOIN_POUSSEE_BANC_JETON`),
  `docker-compose.banc-objets.yml` (VINA Banc d'objets connectés, exécution unique au profil `banc-objets` : tout le
  catalogue confronté au décodeur de production; image depuis `~/project/vina-banc-objets`, compte
  `TELESOIN_BANC_OBJETS_IDENTIFIANT` et `TELESOIN_BANC_OBJETS_MOT_DE_PASSE`).
- **À déployer ensuite** : la version de `develop` (migrations jusqu'à 242).

### 3.2 Azure — production (Canada Central, relève Canada East)

Tranché (E-10, ADR-0133), **rien n'est provisionné**. Il faut, dans l'ordre :

1. **Souscrire l'abonnement** et créer le locataire Entra ID d'hébergement.
2. Provisionner par palier : AKS (Azure RBAC, émetteur OIDC), Key Vault, ACR, PostgreSQL Flexible Server,
   Blob RA-GZRS, Application Gateway v2 + WAF, Azure DNS ([`04-azure-aks.md`](../../deploiement/04-azure-aks.md)).
3. Renseigner `configuration-entra.exemple.json` par palier et les variables `TELESOIN_AKS_*` de la chaîne.
4. Fournir les sept éléments de [`07-secrets-et-configuration-entra-id.md`](../../deploiement/07-secrets-et-configuration-entra-id.md) § 7
   (clé d'attestation, signataires des étiquettes de production, certificats internes…).
5. ~~Écrire l'adaptateur Azure Blob~~ des témoins du journal derrière `CoffreDesAncrages` : **fait** (essayé sur
   Azurite, `CoffreDesAncragesAzureBlobSurAzuriteTest`); reste à le brancher sur le compte de stockage réel.
6. Mener les essais sur l'hébergement réel : bascule de zone, relève, restauration mesurée, RPO du scénario
   rançongiciel avec la copie immuable en Canada East.
7. Obtenir de Microsoft l'engagement de sous-traitance et les attestations SOC 2 / ISO; qualification Pb-E-M (QR-30).

### 3.3 Pipeline par paliers

`dev → preprod → prod`, chaque palier attend le précédent et des **images construites dans la même exécution**
(ou un manifeste existant promu à la main) — [`05-pipeline-par-paliers.md`](../../deploiement/05-pipeline-par-paliers.md),
[`06-devsecops-ci-cd.md`](../../deploiement/06-devsecops-ci-cd.md). Reste hors code : balayage ZAP sur
l'environnement hébergé et **test d'intrusion par un tiers** (E-14).

## 4. Application mobile — APK et magasins

Application Expo 57 / React Native 0.86, paquet `ca.vinaitsolution.telesoin` (Android et iOS), version 1.0.0.

### 4.1 APK d'essai construit en local (sans compte Expo)

Possible dès aujourd'hui sur un poste muni du SDK Android et du JDK 17 :

```bash
cd telesoin/telesoin-mobile
export JAVA_HOME=$(/usr/libexec/java_home -v 17)
export EXPO_PUBLIC_RACINE_API=https://telesoin.vinaitsolution.com   # serveur visé, figé dans l'APK
export EXPO_PUBLIC_FOND_DE_CARTE=/tuiles/rimouski.pmtiles
npx expo prebuild --platform android --clean   # android/ n'est pas versionné
cd android && ./gradlew assembleRelease
# → android/app/build/outputs/apk/release/app-release.apk
```

Limites : signé avec la **clé de débogage** du gabarit — installable par `adb install` ou en téléchargement direct
(« sources inconnues »), **non déposable sur Google Play**; l'adresse du serveur est figée à la construction.

**Construit le 2026-12-03** : `vina-telesoin-1.0.0-essai-ovh.apk` (117 Mo, SHA-256
`1d457366e90c612314caf5ec00e59760e7cfe4e078980a06afe678b15015aaf5`), hors dépôt dans
`~/project/livrables-vina-telesoin/apk/`; serveur `https://telesoin.vinaitsolution.com`. Installé sur émulateur
Android 16 (`TelesoinDemo`) : l'application s'ouvre sur l'écran de connexion, sans plantage. Non éprouvé : connexion
avec un compte de la démonstration, parcours complets sur appareil réel.

La première construction a révélé un défaut corrigé : `src/fr.json` déclarait `CFBundleDisplayName` (clé iOS) pour
toutes les plateformes; Android le recevait sans valeur par défaut et la vérification `lintVitalRelease` refusait la
construction de version — EAS aurait échoué de même. La clé est désormais limitée à iOS.

**Permissions ramenées à l'usage (2026-12-05)** : le manifeste fusionné déclarait `SYSTEM_ALERT_WINDOW` et les
anciennes permissions de stockage, venues du gabarit de `expo prebuild`, et `READ_MEDIA_IMAGES` était déclarée pour la
photo de « Mon compte ». Or le sélecteur du système (`PickVisualMedia` sur Android, PHPicker sur iOS) remet la photo
choisie sans aucune permission, et Google Play refuse `READ_MEDIA_IMAGES` pour un choix ponctuel. « Mon compte »
n'en demande donc plus aucune; `app.json` bloque superposition, stockage ancien et photothèque. Manifeste de version
relu après `prebuild` : seules restent la localisation pendant l'utilisation et les permissions normales des
dépendances (réseau, notifications, biométrie de SecureStore, pastilles). Essais : `src/local/essais/permissions.test.ts`
et parcours Maestro `08-photo-sans-permission.yaml` (PH-01, PH-02).

### 4.2 Construction officielle (EAS) et dépôt aux magasins

| # | À faire | Qui |
|---|---|---|
| 4.2.1 | Comptes **Apple Developer Program** (99 $ US/an) et **Google Play Console** (25 $ US), au nom de l'organisation | Soumissionnaire |
| 4.2.2 | `npm i -g eas-cli && eas login && eas init` (renseigne `projectId` dans `app.json`) | Soumissionnaire |
| 4.2.3 | Remplacer l'adresse d'exemple du profil `production` d'`eas.json` par l'adresse réelle du serveur; vérifier celle du profil `essai` | Soumissionnaire |
| 4.2.4 | **Clé de signature Android** : la confier à EAS (recommandé) ou déposer une clé existante — une clé perdue oblige à republier sous un autre identifiant | Soumissionnaire |
| 4.2.5 | APK d'essai : `eas build --profile essai --platform android` (paquet iOS pour TestFlight avec `--platform all`) | Soumissionnaire |
| 4.2.6 | Production : `eas build --profile production --platform all`, puis `eas submit --profile production` (Android en brouillon, piste interne) | Soumissionnaire |
| 4.2.7 | **Politique de confidentialité** publiée à une adresse stable; fiches *App Privacy* (Apple) et *Data safety* (Google) : données de santé, chiffrées en transit, sans suivi publicitaire | Soumissionnaire, organisme |
| 4.2.8 | Captures d'écran aux formats exigés et **compte de démonstration** pour la revue des magasins | Soumissionnaire |
| 4.2.9 | iOS : construire exige **Xcode 26** (donc macOS 15 ou plus) — le poste actuel (macOS 14) ne construit pas la version iOS; passer par EAS | Soumissionnaire |

### 4.3 Ce qui dépend de l'organisme (E-16, E-21)

- **Notifications poussées** : identifiants APNs (Apple) et FCM (Google) de l'organisme confiés à Expo, adresse de la
  passerelle en exploitation, essai sur appareil réel avec relecture d'un reçu.
- **Distribution** : magasins publics ou **MDM** de l'organisme (question 6.8), effacement à distance, appareils de
  démonstration. La carte de la tournée n'a encore jamais été affichée sur un appareil réel.

## 5. Décisions et réponses attendues de l'organisme

Le détail (critères, comportement de base déjà livré) est dans
[`dependances-externes-pour-finaliser.md`](dependances-externes-pour-finaliser.md). En bref :

| Sujet | Réf. | Ce qu'il faut |
|---|---|---|
| Systèmes du réseau | E-01 à E-04 | Formats et environnements d'essai : I-CLSC, index patient régional, ADT et décès, DCI (QR-24) |
| Échanges de système à système | E-05 | Émetteur de jetons OAuth2 / mTLS (QR-29) |
| Facturation | E-06 | Formats de factures des prestataires, grilles tarifaires |
| Archivage | E-07, 3.8 | Format retenu (PDF/A, FHIR, CDA), durée, lieu, versement BAnQ (Q-16.19) |
| Libellés « fournisseur » | D-01, 1.2 | Sens de « administrateurs du FOURNISSEUR » |
| Champs d'exercice, plans | D-02, D-03 | Partage du dossier de santé; gabarits PTI, PSI, PII |
| Signature | D-04 | Sceau de plateforme ou signature personnelle (LCCJTI), niveau; enregistrement chez VinaSign |
| Routes, confirmation | D-05, D-06 | Critères de routes; mécanismes de confirmation à activer |
| Partenaires | D-07, D-11 | Renseignements ouverts au partenaire; règle d'intégration des pièces; antivirus retenu |
| BI | D-08 | Outil de l'organisme (Power BI) pour la démonstration |
| Recherche | D-09 | L'extraction d'évaluation relève-t-elle de la recherche? |
| Maintenance | QR-32 | Préavis applicable en production (20/30 jours ouvrables ou 7 jours civils) et exemption des correctifs de sécurité urgents |
| Hébergement | QR-30 | Qualification Pb-E-M |
| Soutien | Q-14.1, Q-14.2 | Ligne sans frais, adresse de soutien, heures de soutien technique, contacts 24/7 |
| Jours fériés | 14.8 | Liste contractuelle (voir § 2.2) |

## 6. Points ouverts de la réalisation

| Point | État |
|---|---|
| **Rapport de disponibilité** (17.1) | Calcul et exclusions livrés; la mesure attend la production |
| **Plusieurs instances** (17.5) | Sessions, verrous, quotas, diffusions et présence partagés (ADR-0191, Liquibase 243), essayés sur deux instances réelles; reste un **essai de charge** multi-instances, puis les bascules de nœud et de zone sur AKS (⛔ abonnement) |
| **Microsoft Edge** (23.4) | Mise en page et navigation essayées sous Edge pour Linux (919 contrôles), job `interface-edge` en CI; reste l'essai sur le **poste Windows de l'organisme** (Q-23.4) |
| Dérogation aux conflits bloquants (US-585) | **Fait** (2026-12-04) : assignation, déplacement, remplacement, transfert de charge et son retour, application d'un plan de routes (ADR-0184, note du 2026-12-04) |
| Motif d'un déplacement d'occurrence | **Fait** (2026-12-04) : section « Déplacements » du panneau de l'occurrence (ADR-0184, note du 2026-12-04) |
| Port des compétences | La méthode `deChacun` a été retirée (aucun appelant) ; à rétablir si un écran en a besoin |
| Traductions anglaises | Interface et mode d'emploi **non relus** par une personne de langue anglaise (ADR-0122) |
| Supervision de production | Prometheus et Alertmanager dans AKS, astreinte P1/P2 (E-15) |

## 7. Engagements à signer

Dossier prêt : [`05_gouvernance/24_dossier_a_signer.md`](05_gouvernance/24_dossier_a_signer.md) — 17 engagements
(S-01 à S-17), texte et bloc de signature vides. Reste : les signatures de la personne habilitée du soumissionnaire,
après leurs préalables (Q-13.1, Q-14.1, Q-16.2, durée de verrou); S-17 avant la mise en service.
