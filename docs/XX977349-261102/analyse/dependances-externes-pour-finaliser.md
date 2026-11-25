# Dépendances externes pour finaliser l'application

- **Date** : 2026-11-23 (D-04 et D-06 revus le 2026-11-24, ADR-0093; D-06 revu de nouveau le 2026-11-24, ADR-0103)
- **Objet** : tout ce que l'équipe de réalisation ne peut pas fournir seule pour porter chaque exigence à ✅. Pour
  chaque dépendance : ce qu'il faut, de qui, les critères qui l'attendent, et le **comportement de base déjà livré**,
  valide quelle que soit la réponse — il s'ajustera quand la dépendance sera levée, sans être refait.
- **Source** : matrice `01_analyse/10_exigences_du_devis.md` (colonne « Reste »), registre des questions `questions/`.

## 1. Systèmes et services de l'organisme ou du réseau

| # | Dépendance | De qui | Critères | Comportement de base livré |
|---|---|---|---|---|
| E-01 | **I-CLSC** : format réel (le TSI1 actuel est une hypothèse), transport, nomenclature, environnement d'essai (QR-24) | Organisme, MSSS | 2.6, 19.8 | Transmission par lots TSI1 en SFTP, consignée au journal d'interface, rejouable (ADR-0064) |
| E-02 | **Index patient régional** : protocole, autorité d'attribution, règles d'appariement, environnement d'essai (QR-24) | Organisme, CIUSSS | 3.1, 19.9 | ADT A28/A31/A04/A08/A47 reçus, doublons proposés jamais fusionnés d'office (ADR-0065) |
| E-03 | **ADT des centres hospitaliers et registre des décès** : codes réels de type de patient et de disposition (QR-24) | Organisme | 5.4 | Moteur HL7 v2 MLLP/TLS, situations signalées à l'équipe qui suspend ou écarte (ADR-0063) |
| E-04 | **DCI de l'organisme** : point d'entrée, documents acceptés, contexte signé (QR-24) | Organisme | 19.10 | Notes versées en MDM sur MLLP, appel contextuel par NAM sous session (ADR-0066) |
| E-05 | **Émetteur de jetons OAuth2 / mTLS** pour les échanges de système à système (QR-29) | Organisme | 8.4 (API externe), 19.2 | API d'échange externe `/api/externe/v1` livrée en serveur de ressources OAuth2 (ADR-0096, Liquibase 137) : jetons JWT vérifiés (émetteur, audience, durée courte), clients enregistrés et révocables par l'établissement, scopes, liaison au certificat (RFC 8705) en option, quota et journal; éprouvée contre le **bac à sable Keycloak** (`bac-a-sable/keycloak`); sans émetteur configuré, tout jeton est refusé. Reste : l'émetteur de l'organisme (`TELESOIN_API_EXTERNE_EMETTEUR`, audience), et le relais TLS mutuel de l'hébergeur s'il retient mTLS (E-13) |
| E-06 | **Format des factures** et grilles tarifaires réelles (le TFP1 actuel est une hypothèse) | Organisme, prestataires | 9.1 | Import TFP1, rapprochement ligne à ligne, facturé dans la file des écarts (ADR-0067, ADR-0071) |
| E-07 | **Format d'archivage** (PDF/A, FHIR, CDA) et règles d'archivage de l'établissement (question 3.8) | Organisme | 3.8, 16.19, 22.2 | Export complet JSON et PDF selon les droits, derrière un port qui accueillera le format retenu |

## 2. Hébergement et exploitation

| # | Dépendance | De qui | Critères | Comportement de base livré |
|---|---|---|---|---|
| E-10 | **Hébergeur qualifié au Canada** : sites, zones, redondance, relève, sauvegardes immuables, NTP, WORM | Hébergeur à désigner (Q-13.3) | 13.4, 13.7, 13.14, 17.1–17.5, 20.3, 20.4 | Application conteneurisée, sondes de santé, configuration par environnement |
| E-11 | **Service cartographique hébergé au Canada** (itinéraires, optimisation, géocodage, tuiles) | Organisme / hébergeur (question 6.1) | 6.1, 6.2, 6.3, 6.5, 6.6 | OSRM, VROOM et géocodeur au format Nominatim, éprouvés en conteneur sur le réseau routier de Rimouski (ADR-0062); **fond de carte auto-hébergé** : archive PMTiles des voies produite du même extrait, servie en plages HTTP par nginx, carte MapLibre sur l'écran des routes, aucune requête vers un service de tuiles tiers (ADR-0097); **tracés par les rues** conservés avec le plan (service `route` d'OSRM, Liquibase 144) et **carte de la route du jour sur l'application mobile**, sur la même archive (ADR-0104). Reste : l'hébergeur canadien qui servira l'archive et les moteurs (l'adresse se configure par `TELESOIN_FOND_DE_CARTE` sur le web, `EXPO_PUBLIC_FOND_DE_CARTE` sur l'application mobile), et un extrait de la région complète |
| E-12 | **Stockage objet et coffre de clés réels** : région, redondance, séquestre (QR-19) | Organisme / hébergeur | 3.7, 16.8, 16.10, 22.4 | Pièces jointes chiffrées par établissement sur Azurite; clés sur Lowkey Vault (ADR-0060, ADR-0061). L'antivirus ne dépend plus de l'entrepôt : il analyse le clair à la réception, avant le chiffrement (ADR-0094; produit à fixer sous D-11) |
| E-13 | **Terminaison TLS** (1.2+/1.3, HSTS) et domaines, certificats | Hébergeur | 16.9, 23.10 | Témoins `Secure` derrière TLS, en-têtes de sécurité (essais d'intrusion PT-D02) |
| E-14 | **CI/CD et outillage de sécurité** : exécution de Trivy, Dependency-Check, balayage ZAP, test d'intrusion par un tiers | Hébergeur, tiers qualifié | 13.11, 16.3, 16.4, PT-F01 à PT-F04 | Tâches CI écrites; 36 cas d'intrusion documentés, 31 automatisés (`02_architecture/13_tests_d_intrusion.md`) |
| E-15 | **Supervision et billetterie** : Prometheus, Alertmanager, astreinte, outil ITSM | Hébergeur, organisme (Q-14.1, Q-14.2) | 13.8, 14.1–14.5 | Métriques exposées sous jeton; rapport d'exploitation sans source d'incidents |
| E-16 | **Notifications poussées** (APNs, FCM) et canal pour le répartiteur | Organisme (identifiants APNs/FCM, projet EAS, canal à confirmer), hébergeur | 6.5, 6.7 | **Comblée par du code (2026-11-24, ADR-0095, Liquibase 136)** : boîte d'envoi transactionnelle idempotente, relais à reprise croissante, journal des livraisons; canal dans l'application (STOMP, zone « Notifications » accessible) **réel**; canal mobile Expo Push éprouvé sur **simulateur** du contrat public (ok, `DeviceNotRegistered`, 429, 5xx); enregistrement du jeton et réception dans l'application Expo (`expo-notifications`). **Reste** : identifiants APNs/FCM de l'organisme confiés à Expo (ou adaptateur APNs/FCM direct derrière le même port), adresse de la passerelle en exploitation (`TELESOIN_NOTIFICATIONS_EXPO_ADRESSE`), essai sur appareil réel (E-21) |

## 3. Application mobile

| # | Dépendance | De qui | Critères | Comportement de base livré |
|---|---|---|---|---|
| E-20 | **Modules natifs** : trousseau (`expo-secure-store`), chiffrement natif, détection du réseau (`@react-native-community/netinfo`) | Équipe de réalisation (registre npm désormais joignable) | 4.5, 6.8, 6.9, 16.11, 23.9 | File hors ligne en mémoire, rejouée à la reconnexion, conflits lus au serveur (ADR-0050) |
| E-21 | **Appareils réels et MDM** : démonstration, distribution (magasins ou MDM), effacement à distance | Organisme (question 6.8) | 6.4, 6.8, 23.7, 23.11 | Application Expo exportable, essais sur simulateur; carte de la tournée (MapLibre React Native, ADR-0104) éprouvée par ses essais Node, **jamais affichée sur un appareil** : exige une construction native signée (EAS) et des appareils de démonstration |

## 4. Décisions et réponses attendues de l'organisme

| # | Question | Critères | Comportement de base livré (valide quelle que soit la réponse) |
|---|---|---|---|
| D-01 | 1.2 — « administrateurs du FOURNISSEUR » et libellés d'interface configurables | 1.2 | Référentiels, formulaires, règles, paramètres datés administrables sans livraison |
| D-02 | 4.1 / 4.9 — éléments du dossier de santé soumis aux champs d'exercice; profession déclarée au profil | 4.1, 4.9 | Règles par champ d'exercice pour notes, formulaires, plans et mesures; sans règle, la permission seule décide |
| D-03 | 4.2 — gabarits normés des plans (PTI, PSI, PII) | 4.2 | Types de plan configurables, versions signées, évolution consultable |
| D-04 | 4.8 — niveau de signature au sens de la LCCJTI (sceau de plateforme suffisant, ou signature personnelle certifiée du professionnel?); enregistrement de Télésoin comme application cliente VinaSign et garde de sa clé privée | 4.8, 4.2 | Signature authentifiée, cosignature, approbation par rôle, empreinte du contenu (ADR-0041); **chaque acte scellé** par le fournisseur choisi par établissement — interne par défaut, ou **VinaSign en mode « empreinte »** (CMS CAdES horodaté RFC 3161, aucune donnée de santé transmise), vérifiable au panneau; contrat éprouvé contre le vrai serveur VinaSign en conteneurs (ADR-0093) |
| D-05 | 6.1 — ensemble minimal de critères de routes | 6.1 | Fenêtres, durées, compétences, priorité, quarts, points de départ |
| D-06 | 7.6 / 8.5 — mécanismes de confirmation attendus : **un choix de configuration** depuis l'ADR-0103 (lesquels activer, pour quels profils; tolérance de géolocalisation; signature par un représentant admise) | 7.6, 8.5 | Les cinq candidats livrés au registre, activables par établissement et permis par profil : intervenant (web, mobile), saisie administrative, partenaire sous mandat, **signature de l'usager** (récapitulatif scellé par le port de l'ADR-0093, VinaSign en mode « empreinte »; tracé ou nom tapé), **géolocalisation** minimisée (constat et distance arrondie, aucune coordonnée), **appel** consigné; preuve en ajout seul (ADR-0103). Restent hors de la dépendance : session de signataire VinaSign (VS-ADR-007) si D-04 l'exige, adaptateur de téléphonie si l'organisme le demande, règles de facturation des ententes pour 8.5 |
| D-07 | 8.2 / 8.3 — renseignements « nécessaires » ouverts au partenaire; provisionnement et licences des comptes | 8.2, 8.3, 8.4 | Portail limité aux orientations et mandats, sous consentement; isolement vérifié par essai d'architecture |
| D-08 | 11.3 — exploitation autonome attendue (vue analytique, connecteur BI, constructeur de rapports) : **la réponse se réduit au choix de trois paramètres** de l'établissement (module « rapports ») — `accesEnLectureAnalytique`, `fluxODataAnalytique`, `constructeurDeRapports` —, et à l'outil de BI de l'organisme pour la démonstration | 11.3 | Dictionnaire de données (vues analytiques comprises), extraction pseudonymisée, rapports filtrables avec vues enregistrées; **les trois mécanismes livrés, éteints par défaut** (ADR-0098) : comptes PostgreSQL de lecture des vues `analytique` par établissement (exploitation, mot de passe montré une fois, révocation, journal), flux OData v4 authentifié par la base, constructeur de rapports à liste blanche avec export CSV et rapports enregistrés |
| D-09 | 16.18 — l'extraction d'évaluation relève-t-elle de la recherche? | 16.18 | Extraction pseudonymisée, non filtrée par consentement de recherche tant que la réponse manque |
| D-10 | Signatures et engagements contractuels (13.x, 14.x, 15.x, 20.x, 21.x, 22.x) | sections 13 à 22 | Documents produits, à signer |
| D-11 | 3.7, 8.4 — pièces déposées par les partenaires : règle d'intégration au dossier (qui accepte, quelles catégories); **antivirus retenu par l'organisme** : produit, hébergement du service, politique de mise à jour des signatures, règle des fichiers non analysés (refuser ou accepter en le signalant) | 3.7, 8.4 | Dépôt contrôlé (liste blanche, signature binaire, 8 Mo, nom assaini, SHA-256) en quarantaine chiffrée; acceptation par l'équipe du mandat qui verse au dossier, refus motivé (ADR-0089). **Antivirus livré (ADR-0094)** : port transversal `AnalyseurDeFichiers` sous contrat, **adaptateur ClamAV** (`clamd` `INSTREAM` en TCP) choisi par configuration et **éprouvé contre `clamd` réel en conteneur** (`clamav/clamav:1.4`, EICAR, indisponibilité, délai, taille limite); appliqué à la réception des pièces jointes et des pièces déposées : menace refusée et journalisée avec sa signature, non analysé refusé ou admis en le signalant selon `telesoin.antivirus.si-non-analyse`, verdict conservé et affiché; service `clamav` au docker-compose. Reste 🟡 : ClamAV n'est pas encore **le produit retenu par l'organisme**; brancher le sien = renseigner l'hôte, ou un autre adaptateur soumis au même contrat |

## 5. Comment lever une dépendance

1. La réponse ou l'accès est consigné au registre des questions (`questions/`).
2. L'ajustement se fait derrière le port déjà en place (format, service, canal) — le comportement de base n'est pas
   refait.
3. Le critère est rejoué contre le service réel; il passe à ✅ quand la preuve automatisée existe sur ce service.
