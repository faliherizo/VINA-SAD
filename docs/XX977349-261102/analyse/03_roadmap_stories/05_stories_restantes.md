# 5. Stories restantes — état au 2026-12-10

> Réponse à la question « est-ce que toutes les stories sont traitées ? ». **Non** : toutes les stories du backlog
> sont livrées, mais il reste dix stories logicielles, plus les attentes externes (§ 3). Ce document les liste. Elles
> se traitent **une à une, dans l'ordre du § 2**, ou deux à la fois par des agents si elles sont indépendantes
> (autorisé le 2026-12-09). Chacune est vérifiée (unitaires, BDD, architecture, intégration,
> Karma et porte de couverture, e2e), fusionnée dans `develop`, indexée et poussée avant la suivante. Son statut
> est mis à jour ici.

## 1. Ce qui est traité

| Ensemble | Stories | État | Preuve |
|---|---|---|---|
| Backlog d'origine | US-101 à US-107, US-201 à US-209, US-301 à US-312, US-401 à US-430 | ✅ part logicielle livrée par les lots A à K. Restent externes : US-409 (I-CLSC, QR-24), US-402 (index patient, QR-24), US-418 (stockage réel, QR-19), US-423 (cartographie, E-11) — § 3 | Planification [04](04_planification_exigences_non_conformes.md), ADR-0001 et suivants, matrice [10](../01_analyse/10_exigences_du_devis.md) |
| Revue de conformité et refonte SAD | US-554 à US-595 | ✅ toutes réalisées | Colonne « Priorité — état » du [backlog](02_backlog_stories.md) |
| Addenda no 2 | US-596 à US-601 | ✅ toutes réalisées (2026-12-07) | Backlog § 4.5 |
| Travaux du 2026-12-08 et 2026-12-09 | Espace de super-administration (ADR-0204), porteurs des tâches (ADR-0203), pagination des tableaux (ADR-0198) | ✅ | ADR correspondants |

La matrice du Devis compte **0 critère absent (❌)**. Les 106 critères partiels (🟡) attendent presque tous une
décision, un compte ou une infrastructure de l'organisme (§ 3). Les seuls restes **logiciels** relevés dans la
matrice sont repris au § 2 (US-604 à US-607).

> Le [journal de réalisation](03_journal_realisation.md) n'a pas été tenu après le 2026-11-17. Le suivi s'est fait
> dans le planificateur (jusqu'au 2026-11-22), puis dans la colonne d'état du backlog et dans les ADR. Ce document
> devient le point de suivi des restes.

## 2. Stories restantes, dans l'ordre de traitement

| Ordre | Story | Description | Source | Statut |
|---|---|---|---|---|
| 1 | **US-602** | **Pagination de toutes les listes que le serveur découpe** : dix lignes par page, chaque page demandée au serveur, la page montrée relue après un geste. Dix-sept listes, dont le registre des usagers, la file des demandes et la chronologie du dossier. | Demande du 2026-12-09 (registre OVH à plus de 10 lignes), ADR-0205 | ✅ 2026-12-09 (Karma 2808/2808, e2e 1405/1405) |
| 2 | **US-603** | **Saisie à suggestions dès trois caractères** pour choisir une personne existante : proche aidant (personne-ressource de la fiche) et création d'un compte. Même composant accessible que la recherche des porteurs de tâche (ADR-0203). | Demande du 2026-12-08, ADR-0206 | ✅ 2026-12-09 (Karma 2812/2812, e2e 2/2 et 93 voisins) |
| 3 | **US-604** | **Derniers refus du domaine passés aux clés et traduits** : ceux des exceptions spécialisées et ceux de l'évaluateur des formulaires, encore en français seul. | Critère 1.2 (reste logiciel), ADR-0208 | ✅ 2026-12-10 (320 clés fr/en; API 9926 essais) |
| 4 | **US-605** | **Tracé de la route exécutée**, derrière un réglage d'établissement **éteint par défaut**. Allumé, l'application recueille les positions pendant la tournée seulement, minimisées. La comparaison au plan reprend ces positions. | Critère 6.6 : le choix de vie privée reste celui de l'organisme, le logiciel en fait un réglage; ADR-0207 | ✅ 2026-12-10 (API 9926 essais, Karma 2818, e2e 3/3, mobile 8/8) |
| 5 | **US-606** | **Signature de l'usager sur place** (signataire invité, représentant légal) par une session intégrée VinaSign. VinaSign est corrigé sur une branche séparée : type de signataire « sur place » et signature d'une enveloppe « empreinte ». | Critère 7.6, ADR-0126 § Reste | ✅ 2026-12-10, intégrée à develop |
| 6 | **US-607** | **Plusieurs instances de l'API et du serveur média**. Le serveur média partage son état par Redis. Un essai de charge couvre deux instances avec sessions, compteurs et présence partagés. | Critère 17.5 (reste logiciel) | ✅ 2026-12-10, intégrée à develop (ADR-0210, Liquibase 249; JMeter 394/394 sur deux instances) |
| 6 bis | **US-612** | **Cartographie de démonstration à base d'OpenStreetMap sur OVH** : routes (OSRM), optimisation (VROOM), géocodage et fond de carte open source pour montrer les critères 6.1 à 6.7 au client. Extrait régional réduit (Gaspésie, Bas-Saint-Laurent) et limites mémoire, l'hôte étant partagé. La RAM est mesurée avant et après. Données de démonstration fictives seulement. | Décision du 2026-12-09 en réponse à E-11 pour la démonstration; en production, E-11 reste externe (hébergement au Canada) | ✅ 2026-12-10 : ADR-0212; cartographie OSRM, VROOM, Nominatim et fond de carte sur OVH, éteinte par défaut, déposée hors livraisons (`deposer-la-cartographie.sh`); RAM disponible 1 893 → 1 522 Mo (≈ 0,4 Go, limites 96 / 192 / 640 Mio); campagne OVH 6.1-1 à 6.7-1 réussie (C612H) |
| 7 | **US-608** | **Restes fonctionnels relevés en campagne OVH** : supprimer un brouillon de questionnaire jamais publié, présenter les professions désactivées, purger les données que les campagnes e2e accumulent sur la démo, retirer une correspondance le jour même. Chacun est vérifié avant d'être corrigé. **Fait** : (1) « Abandonner le brouillon » d'un questionnaire jamais publié (DELETE, refusé s'il a une version); (2) mesuré sur OVH, 7 professions désactivées sur 19 : l'écran Référentiels les masque sur demande (montrées par défaut, FONC-T04), monter et descendre passent par-dessus; (3) mesuré, 7 brouillons jamais publiés sur 18 : la campagne les abandonne au début de 4.3-1; le reste est historique ou dossier clinique, qui ne s'efface pas; (4) retrait d'une correspondance qui n'a pas encore valu (ADR-0211, Liquibase 250). | Constats des campagnes OVH (2026-12) | ✅ 2026-12-10 (API 4141 + 2776 + 1075 + bootstrap, Karma 2822/2822) |
| 8 | **US-609** | **Base de données multi-SGBD** (SQL Server ou Oracle en plus de PostgreSQL), en s'appuyant sur `vhp-socle` (`vhp-persistance` : RLS SQL Server, VPD Oracle, dialectes). ADR d'abord (migration module par module ou couche maison), puis inventaire du SQL propre à PostgreSQL, puis lots. | Demande du 2026-12-07 | 🟡 2026-12-10, sur branche : **lot a fait** — ADR-0213 (SQL Server d'abord, couche mince calquée sur `vhp-persistance`, le socle étant en Java 25 / Boot 4.1), inventaire [19](../02_architecture/19_inventaire_sql_propre_a_postgresql.md), socle `infrastructure.sgbd`, SQL Server 2022 en Testcontainers, journal SQL Server et fichier portable (Liquibase 251), compteur de débit porté et vérifié sur les deux SGBD. Restent les lots 8 b à 8 i |
| 8 b | **US-609-b** | **Cloisonnement sur SQL Server** : Security Policy à prédicat sur `SESSION_CONTEXT`, `ContexteSession` par SGBD, `CloisonnementDeLaBase` délégant au dialecte; essais d'isolation sur les deux SGBD (37 migrations à politique) | ADR-0213, ADR-0090 | ⏳ |
| 8 c | **US-609-c** | **Haute disponibilité portée** : sessions Spring Session JDBC, ShedLock, échecs du flux (249), présence temps réel (`now()` → horloge injectée, `on conflict`) | ADR-0213, ADR-0049, ADR-0210 | ⏳ |
| 8 d | **US-609-d** | **Lectures portables** : UUID par le dialecte (388 lectures), `limit/offset` (42), booléens littéraux (33), modules sans upsert ni déclencheur (≈ 70 classes) | ADR-0213, inventaire 19 | ⏳ |
| 8 e | **US-609-e** | **Upserts** : 32 `on conflict` dans 22 classes en `merge … with (holdlock)` | ADR-0213 | ⏳ |
| 8 f | **US-609-f** | **Migrations procédurales** : déclencheurs « en ajout » (342 occurrences, 77 fichiers), fonctions, vues analytiques (120, 139), comptes de lecture, catalogue `pg_*` | ADR-0213 | ⏳ |
| 8 g | **US-609-g** | **Démarrage complet de l'API sur SQL Server** : profil, journal complet, fumée e2e, tranche « sqlserver » de la chaîne d'intégration | ADR-0213, ADR-0183 | ⏳ |
| 8 h | **US-609-h** | **Montée Java 25 / Spring Boot 4.1**, puis `vhp-persistance` à la place du paquet `sgbd` | ADR-0213 | ⏳ |
| 8 i | **US-609-i** | **Oracle 23ai** : `DialecteOracle`, propriétés de type, VPD par `VHP_CTX_PKG` | ADR-0213 | ⏳ |
| 9 | **US-610** | **Application mobile contre l'API OVH** : rejouer les fonctions mobiles (intervenante, usagère, proche) contre le vrai serveur de démonstration, plus seulement contre la doublure. **Fait** : passe Maestro de l'APK Android sur émulateur contre l'API OVH (`.maestro/ovh/`, `outils/ovh/`), cas OM-I, OM-U, OM-P, OM-J, OM-A; quatre défauts corrigés — D1 `mes-acces` sans le nom de la personne (API + mobile), D2 compteur « Tâches » d'équipe, D3 écrans poussés ouverts au défilement de la liste, D4 ses propres messages comptés non lus. OM-I-08 attend US-612; OM-P-01 attend le déploiement de D1. iOS non joué (Xcode 16.2 < 26). | Demande du 2026-12-07 | ✅ 2026-12-10 (OVH : 22 cas ✅, OM-P-01 ⏳ déploiement, OM-I-08 ⏳ US-612; mobile npm test ≥ 96 %/fichier, Playwright mobile-natif 176/176, application 485 BDD) |
| 10 | **US-611** | **E2e complets sur OVH, web et mobile, avec vidéos vitrine** : toutes les exigences fonctionnelles, y compris ajout, modification, refus et consultation. Les vidéos sont tournées à vitesse normale, sans sous-titres. Cette story passe en dernier. | Demande du 2026-12-07 | ✅ 2026-12-10 : campagne web sur OVH, 98 cas filmés réussis plus 10 cas d'accès (OVH-6.1-2 non joué); film narré de 34 min 13 s, 98 cas, 70 critères (`npm run videos:ovh`); mobile sur OVH rejoué (US-610) |
| 11 | **Revue finale** | **Réanalyse de conformité des exigences fonctionnelles** : une fois toutes les stories traitées, chaque exigence fonctionnelle du devis est relue contre le code livré et ses essais, pas contre la matrice. Le résultat attendu est 100 % implémenté, hors dépendances externes (§ 3). Chaque écart trouvé devient une story. | Demande du 2026-12-09 | ✅ 2026-12-10 : [revue](../06_ecarts/02_revue_finale_2026-12-10.md) — 58 ✅, 8 ⚠️, 0 ❌, 3 ⛔; les huit partiels deviennent US-613 à US-620 |
| 12 | **US-613** | **Paramètres SAD réglables par territoire et unité** : délais cibles, tolérance d'écart de route, sévérité des conflits, seuil de note tardive, durée hors ligne — en plus des 4 déjà réglables. | Revue finale, critère 1.3 | ✅ 2026-12-11 (ADR-0214, sans migration) : 5 paramètres inscrits localisables, lus au lieu de l'objet (équipe → unité, intervenante → port d'attache, usager → territoire); écran et OpenAPI à jour. Essais : application 2 749 réussis (classes touchées 100 % de lignes), BDD 8 scénarios / 36 étapes, `SocleOrganisationnelSurPostgresTest` 6/6, architecture et configuration réussis, Karma 2 844 réussis (porte : lignes 99,78 %, 670/670 fichiers ≥ 96 %). Limite : surcharge par unité sans effet sur un paramètre lu à l'usager. |
| 13 | **US-614** | **Préremplissage enrichi des formulaires** : prénom, adresse ou lieu de prestation, NAM, langue, personnes-ressources, milieu de vie, plan en vigueur, dernière note. | Revue finale, critère 4.4, ADR-0217 | ✅ 2026-12-11 : douze sources de plus, une famille par module lue par ses ports (plan et note muets sans droit ou hors portée d'équipe); domaine 4051 essais, application 2758 essais dont BDD 493 scénarios (US-614 : 8/8), architecture 59/59, PostgreSQL `PreremplissageEnrichiSurPostgresTest` 1/1 et `FormulairesEnrichisSurPostgresTest` + `AdaptateursDesFormulairesDeTerrainTest` 9/9; couverture 100 % lignes et branches sur chaque classe ajoutée ou modifiée; sans migration ni écran touché |
| 14 | **US-615** | **Gabarits de note au cycle des formulaires** : version d'essai, publication, retrait daté et motivé. | Revue finale, critère 4.10 | ⏳ |
| 15 | **US-616** | **Conciliation par prestataire** : ne compter que le réalisé sous le mandat du prestataire qui facture. | Revue finale, critère 9.1 | ✅ 2026-12-11, sur branche `us-616-conciliation-par-prestataire` (ADR-0216, sans migration) : une ligne ne concorde qu'avec le réalisé rendu par le prestataire sous son mandat, écart `REALISE_HORS_MANDAT` traduit fr/en. Domaine 1589 essais dont BDD 535 (CE-01 à CE-05 US-616), application 485 BDD + essais facturation, architecture 53/53, intégration PostgreSQL 7/7 (`FacturationSurPostgresTest` › conciliationParPrestataire), Karma 2838/2838 et porte UI ≥ 96 % par fichier |
| 16 | **US-617** | **Avis au partenaire des modifications** : échéance ou priorité d'une demande confiée, pièce partagée ou retirée, décision sur un dépôt ou un service déclaré, plan partagé modifié. | Revue finale, critère 8.6 | ⏳ |
| 17 | **US-618** | **Détail des indicateurs** pour les 6 autres rapports et les tuiles des tableaux de bord. | Revue finale, critère 11.2 | ⏳ |
| 18 | **US-619** | **Extraction pseudonymisée SAD élargie** : plans PII/PSI, évaluations, notes, orientations et mandats, heures autorisées. | Revue finale, critères 11.1 et 11.3 | ⏳ |
| 19 | **US-620** | **Restes mineurs** : plusieurs responsables d'un partenaire à l'écran (8.1); confirmation mobile avec lieu, service et tâches (7.1); correction à l'écran d'une fiche d'une version retirée (4.6); matrice réalignée sur le code (revue § Matrice). | Revue finale | ⏳ |

## 3. Attentes externes — signalées, jamais inventées

Ces restes ne sont pas des stories logicielles : le mécanisme est livré, et il manque une décision, un compte ou un
appareil de l'organisme. Le détail est dans la matrice [10](../01_analyse/10_exigences_du_devis.md) et dans
[dependances-externes-pour-finaliser.md](../dependances-externes-pour-finaliser.md).

| Famille | Critères | Ce qui manque |
|---|---|---|
| I-CLSC, index patient, ADT, DCI | 2.6, 3.1, 5.4, 19.8 à 19.11 | Spécifications et environnements réels (QR-24) |
| Hébergement Azure | 13.2 à 13.9, 13.14, 16.8 à 16.10, 16.14, 17.1 à 17.5, 20.3, 20.4, 22.4 | Abonnement à souscrire, essais de bascule, attestations |
| Cartographie au Canada | 6.1 à 6.3, 6.5 à 6.7 | Service cartographique de **production** hébergé au Canada (E-11). La démonstration passe par OpenStreetMap (US-612) |
| Appareils réels et MDM | 4.5, 6.4, 6.8, 6.9, 7.6, 16.11, 23.1, 23.6 à 23.11 | Construction EAS signée, appareils, MDM (23.8) |
| Décisions de l'organisme | 1.2, 3.7, 3.8, 4.1, 4.2, 4.8, 4.9, 8.2 à 8.5, 9.1, 16.12, 16.13, 18.8, 18.13, 19.7, 20.2 | Réglages à choisir (mécanismes livrés, éteints ou par défaut) |
| Engagements à signer, soutien humain | 13.1, 13.10, 14.1 à 14.8, 15.1 à 15.6, 16.1, 16.2, 17.3, 17.4, 19.1, 20.1, 20.5, 20.6, 21.1 à 21.7, 22.1 à 22.3 | Dossier prêt à signer (24), coordonnées, ligne sans frais |
| Outils de l'organisme | 11.3 (Power BI), 23.3 (Microsoft 365) | Démonstration sur ses outils |
