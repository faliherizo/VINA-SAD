# Rapport d'avancement — conformité au Devis XX977349-261102

- **Date** : 2026-11-23
- **Branche** : `develop` (dépôt VINA-SAD)
- **Sources** : matrice `01_analyse/10_exigences_du_devis.md`, planification `03_roadmap_stories/04_planification_exigences_non_conformes.md`

## 1. État de conformité

| Volet | ✅ Conforme | 🟡 Partiel | Autres |
|---|---:|---:|---|
| Exigences fonctionnelles (sections 1 à 12) | **42** | **28** | — |
| Exigences techniques et de service (sections 13 à 23) | 21 | 75 | 🏗 11 (hébergeur), 📄 3, ❌ 1 |

Règle appliquée : ✅ seulement quand le logiciel **et** une preuve automatisée existent; tout ce qui n'a été éprouvé que
sur bac à sable ou simulateur reste 🟡 jusqu'à l'essai contre le service réel; en cas de doute, 🟡. Rien n'est inventé
pour une dépendance externe : elle est nommée.

## 2. Livré au cours de cette période (poussé sur `develop`)

| Commit | Contenu | Critères |
|---|---|---|
| `85d06776` | Application du plan de routes aux assignations, avis aux intervenants (ADR-0069, Liquibase 113) | 6.5 |
| `4fda6af0` | Consignes de sécurité sur la route; route exécutée et motifs d'écart (ADR-0070); facturé dans la file des écarts (ADR-0071); anomalies de planification (ADR-0072); modification d'une route à la main (ADR-0073) | 3.5 ✅, 7.4 ✅, 19.14 ✅, 6.2, 6.6, 6.7 |
| `8813be74` | Appels reliés aux occurrences planifiées (ADR-0074); essai d'architecture de l'isolement des partenaires | 5.8, 8.3 |
| `c34a5e26` | Historique des rattachements en ajout seul (ADR-0075); synthèse intégrité et provenance | 16.17 ✅ |
| *ce commit* | Notes d'intervention et addenda signables; suite e2e des exigences du Devis; tests d'intrusion; ce rapport | 4.8 |

Chaque livraison a passé la vérification complète : Maven (unitaires, BDD, intégration sur PostgreSQL réel,
architecture), Karma (couverture ≥ 98 % des lignes, aucune classe sous 96 %), Playwright (≈ 1 200 essais bout en bout
dont l'accessibilité axe-core à quatre largeurs) et la suite des exigences.

## 3. Les 28 exigences fonctionnelles 🟡, classées par ce qui les retient

### A. Logiciel livré, éprouvé sur bac à sable ou simulateur — attend le service ou l'environnement réel de l'organisme (10)

| Critère | Exigence | Ce qui reste (matrice) |
|---|---|---|
| 2.6 | La SOLUTION transmet à I-CLSC, les dates d'ouverture, les statuts, ass… | Format, transport et nomenclature réels d'I-CLSC (QR-24 : format TSI1 d'hypothèse); essai contre l'environnement d'I-CLSC. |
| 3.1 | La SOLUTION crée ou rapproche le dossier usager à partir de l'index pa… | Essai contre l'index régional (QR-24); identifiants I-CLSC reçus d'I-CLSC (sens entrant). |
| 3.7 | La SOLUTION permet de joindre au dossier des documents, photos et autr… | Compte de stockage réel, région et redondance à fixer (**QR-19**); conservation **par catégorie** non réalisée (les pièces suivent celle du dossier) et analyse antivirus à l'entrepôt : décisions à valider (ADR-0061). 🟡 jusqu'à un essai contre le stockage réel. |
| 5.4 | La SOLUTION permet de recevoir ou d'identifier, lorsque l'interface es… | Essai contre les systèmes sources réels de l'organisme (QR-24 : ADT du CH, registre des décès; codes réels de type de patient et de disposition); annulation d'un ADT (A11, A13). |
| 6.1 | La SOLUTION génère et optimise les routes par professions, catégories… | Éprouvé sur bac à sable : service cartographique hébergé au Canada et ensemble minimal de critères à fixer avec l'organisme (question 6.1). Professions et prestataires externes non distingués (les compétences en tiennent lieu). |
| 6.2 | Le répartiteur peut modifier une route, verrouiller certaines interven… | Éprouvé sur bac à sable (matrice OSRM en conteneur) : service cartographique réel à fixer. |
| 6.3 | La SOLUTION affiche les routes sur une carte avec la séquence, les dis… | Sans fond de carte : tuiles à héberger au Canada (service cartographique à fixer). |
| 6.5 | La SOLUTION permet la réaffectation rapide d'une route ou d'interventi… | Plan produit par l'optimiseur sur bac à sable (service cartographique réel à fixer, ADR-0062); avis non poussé hors de l'application (notification mobile à décider). |
| 6.6 | La SOLUTION conserve la route planifiée, la route exécutée et les moti… | Route planifiée produite sur bac à sable (OSRM/VROOM en conteneur) : à éprouver sur le service cartographique retenu par l'organisme. |
| 9.1 | La SOLUTION assure que les services facturés concordent avec les servi… | Format réel des factures et grilles tarifaires de l'organisme (format TFP1 d'hypothèse); réalisé rattaché au prestataire. |

### B. Logiciel livré — attend une décision ou une réponse de l'organisme (questions ouvertes) (12)

| Critère | Exigence | Ce qui reste (matrice) |
|---|---|---|
| 1.2 | Les libellés, listes de valeurs, règles, formulaires et paramètres loc… | Libellés de l'interface (écrans, menus) non configurables (fichiers `i18n`); 2 énumérations métier encore codées (`Role`, `NiveauAlerte`, cf. `ListesMetierArchitectureTest`); « règles » hors formulaires limitées aux transitions de tâches et aux protocoles; la … |
| 3.8 | La SOLUTION permet l'export complet du dossier selon les droits, les f… | **Format d'archivage non confirmé** (question 3.8 : PDF/A, FHIR, CDA) : le PDF n'est pas validé PDF/A et le JSON n'est ni FHIR ni CDA — à produire derrière le même port une fois le format choisi. Règles d'archivage de l'établissement (durée, lieu, signature de… |
| 4.1 | La SOLUTION permet à chaque catégorie d'intervenants autorisés de docu… | Reste (🟡 en cas de doute) : les éléments du dossier de santé (problèmes, allergies, médication, consultations) restent sous leur seule permission, sans règle par champ d'exercice — à confirmer comme « observations » au sens du critère; le partage des champs d'… |
| 4.2 | La SOLUTION permet de produire et de suivre les plans requis au SAD, n… | Signature : faite par le lot A4 (ADR-0041) — chaque version d'un plan se signe par son auteur et, selon la règle de l'établissement, se cosigne et s'approuve (panneau « Signature » sous la version); gabarits normés non confirmés (point ambigu 4.2 : constats et… |
| 4.8 | La SOLUTION permet la signature électronique, l'approbation et la cosi… | **Niveau de signature** au sens de la LCCJTI non décidé (point ambigu 4.8 : signature authentifiée livrée, certificat documenté dans ADR-0041); décisions à valider par l'organisme (rôle et non profession, une preuve d'identité par acte); démonstration par rôle… |
| 4.9 | La SOLUTION offre des formulaires, gabarits de notes, évaluations, pla… | Formulaires, gabarits de notes et types de plan sont ciblés par la même règle; reste à valider que la profession vient du profil, déclaré par son titulaire (règle de pertinence, non d'accès) : 🟡 jusqu'à cette validation par l'organisme. |
| 6.7 | La SOLUTION détecte les interventions impossibles à planifier, demeuré… | Notification **poussée** au répartiteur (canal à décider, ADR-0072); plan de routes éprouvé sur bac à sable. |
| 7.6 | La SOLUTION permet plusieurs mécanismes de confirmation du service sel… | La liste des mécanismes attendus (signature de l'usager, géolocalisation, appel, portail partenaire) reste une question ouverte (Q-7.6) : rien n'est inventé. |
| 8.2 | La SOLUTION offre un accès partenaire sécurisé (portail) limité aux pa… | **Documents** : aucun document du dossier ni pièce jointe n'est ouvert au partenaire (aucun stockage chiffré, critère 3.7); provisionnement et licences des comptes partenaires (question 8.2/8.3); liste des renseignements « nécessaires » au mandat à valider. |
| 8.3 | La SOLUTION permet de gèrer différents types de prestataires du contin… | Règles par type limitées à deux attributs (à compléter selon l'organisme); provisionnement des comptes et licences (question 8.2/8.3). |
| 8.5 | La SOLUTION permet aux partenaires de confirmer les services dispensés… | La confirmation porte sur les visites que l'établissement planifie sur la demande mandatée : un service du partenaire non planifié dans la plateforme ne se confirme pas (question 7.6 : mécanismes attendus). |
| 11.3 | La SOLUTION fournit un dictionnaire de données documenté et permet l'e… | L'**exploitation autonome** n'est pas démontrable en l'état : ni accès en lecture à une vue analytique ou à un entrepôt, ni connecteur BI, ni constructeur de rapports dans la solution. Ce que l'organisme attend est une **question ouverte** (registre ci-dessous… |

### C. Application mobile — modules natifs à installer et démonstration sur appareil réel (4)

| Critère | Exigence | Ce qui reste (matrice) |
|---|---|---|
| 4.5 | La SOLUTION permet une saisie progressive avec brouillon, reprise ulté… | Mobile : le trousseau natif (`expo-secure-store`) et un chiffrement natif ne sont pas installés (ADR-0050) : la note de terrain en cours reste en mémoire seulement et se perd si l'application est fermée avant la mise en file. |
| 6.4 | La SOLUTION transmet à l'intervenant son horaire, sa route et les rens… | **Route** (cartographie, lot H bloqué) absente; démonstration sur appareil réel à faire. |
| 6.8 | La SOLUTION fonctionne en mode hors ligne sécurisé pour consulter l'ho… | `expo-secure-store` et un module natif de chiffrement à installer (aucun réseau ici) — d'ici là, une saisie hors ligne ne survit pas à la fermeture de l'application; formulaires (A3) non emportés; question 6.8 (durée maximale, MDM) ouverte. |
| 6.9 | Les données saisies ou modifiées hors ligne sont synchronisées automat… | Détection du retour du réseau (NetInfo non installé) et persistance chiffrée sur l'appareil réel à compléter; écran de réconciliation des conflits à faire (la saisie se lit au serveur). |

### D. Travail logiciel encore possible sans dépendance externe (2)

| Critère | Exigence | Ce qui reste (matrice) |
|---|---|---|
| 5.8 | La SOLUTION permet de planifier et suivre les visites à domicile, appe… | Les **consultations consignées** au dossier de santé ne sont pas reliées à une occurrence; semences de modes à valider avec l'organisme (référentiel administrable). |
| 8.4 | La SOLUTION permet des échanges bidirectionnels avec les partenaires a… | **Pièces jointes** : absentes (aucun stockage chiffré, critère 3.7). Disponibilités des partenaires non tenues; aucune API d'échange externe. |

**Lecture** : 26 des 28 attendent l'organisme (service réel, décision, question ouverte) ou l'appareil réel; deux
gardent du travail logiciel faisable sans dépendance : relier les consultations consignées aux occurrences (5.8), et
tenir les disponibilités des partenaires (8.4).

## 4. Essais bout en bout des exigences fonctionnelles du Devis

- **Cas** : `telesoin-ui/e2e/exigences/cas-des-exigences-du-devis.md` — 70 critères, compte et écran par critère,
  preuve attendue, refus.
- **Données** : `telesoin-ui/e2e/exigences/donnees/exigences-du-devis.json` — 84 vérifications d'écran, 33 refus.
- **Essais** : `exigences-du-devis.spec.ts` (projet `exigences`) — pour chaque critère, l'écran s'ouvre pour le compte
  habilité, affiche son titre et sa preuve en français, sans violation d'accessibilité; les comptes non habilités en
  sont tenus à l'écart; un essai de cohérence fait échouer la suite si la matrice et les données divergent.
- **Résultat** : **118 essais verts** sur l'API simulée.

## 5. Tests d'intrusion (PenTest)

- **Plan et résultats** : `02_architecture/13_tests_d_intrusion.md` — 36 cas (OWASP ASVS niveau 2, Top 10 2021, API
  Security 2023) : authentification et session, autorisation et cloisonnement, injection, exposition et configuration,
  logique métier et intégrité, outillage.
- **Essais** : `IntrusionHttpSurPostgresTest` — 15 essais en **configuration de production** (en-têtes d'identité
  éteints, session serveur, jeton anti-rejeu) sur PostgreSQL réel : usurpation par en-têtes, force brute et
  verrouillage, fixation de session, anti-rejeu, IDOR entre établissements, élévation verticale (intervenant,
  administrateur, partenaire), journalisation des refus, injection SQL, erreurs sans pile, JSON malformé, en-têtes de
  sécurité, actionneur, CORS, pagination bornée.
- **Résultat** : 31 cas automatisés et verts, 1 couvert indirectement (PT-B04), 4 outillés à exécuter (balayage
  dynamique, analyse des dépendances en CI, test par un tiers, TLS de l'hébergement). **Aucune faille relevée.**

## 6. Ce qui reste, et à qui

| Pour l'organisme | Pour l'hébergeur | Pour l'équipe de réalisation |
|---|---|---|
| Répondre aux questions ouvertes (QR-24 interfaces, 3.8 format d'archivage, 6.1 critères de routes, 7.6 mécanismes, 8.2/8.3 portail, 11.3 exploitation autonome, 1.2 administrateurs du fournisseur) | Service cartographique hébergé au Canada; compte de stockage et coffre de clés réels (QR-19); environnement d'essai et CI | Installer les modules natifs mobiles (trousseau, chiffrement, réseau) et démontrer sur appareil; 5.8 consultations; 8.4 disponibilités des partenaires; outillage F du PenTest |
| Valider les décisions des ADR « Proposé » (0069 à 0075) | Sondes, Prometheus, astreinte (14.x) | Rejouer chaque critère 🟡 contre le service réel dès qu'il est disponible |
