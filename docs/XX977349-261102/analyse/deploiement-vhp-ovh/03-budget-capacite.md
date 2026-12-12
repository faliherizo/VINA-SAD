# 03 — Budget de capacité (mémoire et disque)

Les valeurs sont en Mio, sauf indication. Le « mesuré » vient de l'hôte (02). « Attendu » est la mémoire résidente
estimée en régime établi, sous les drapeaux de JVM de l'ADR-0241. Elle se fonde sur les JVM comparables mesurées sur
l'hôte : `pci-dev-api`, Java 25 / Spring Boot 4.1, occupe 288 + 249 échangés, et `geps-backend` 144 + 199.
Chaque estimation se **remesure** à la fin de sa vague (`docker stats --no-stream`, `free -m`).

## 1. Ce qui est disponible

| Poste | Mio |
|---|---:|
| Disponible le 2026-12-12 (`available`) | 3 112 |
| + libéré par l'arrêt des 19 conteneurs hors santé (vague 0, mémoire résidente mesurée) | + 2 807 |
| **= disponible attendu après la vague 0** | **≈ 5 919** |
| − réserve : pages encore échangées des applications gardées (≈ 2 294 Mio y restent), cache de pages pour SQL Server et Kafka, `docker load`, dockerd | − 1 200 |
| **= utilisable pour VHP** | **≈ 4 719** |

**Sources de plus**, sur décision (D-02) :

| Source | Mio libérés |
|---|---:|
| `vina_analytics` + `vina_analytics_postgres` | ≈ 238, + 313 échangés |
| `vina_rabbitmq` (usage non vérifié) | ≈ 47, + 91 échangés |
| Royaumes PCI repris dans le Keycloak de VinaSign (story PCI à part) | ≈ 391, + 194 échangés |

## 1 bis. Mesuré le 2026-12-12, vina-cms gardé (vagues 0 et 1 exécutées, 07)

La décision du 2026-12-12 garde `vina_cms_backend` et `vina_cms_postgres` : l'arrêt ne porte que sur 17 conteneurs,
et le libéré attendu tombe de 2 807 à ≈ 2 253 Mio (− 554 de cms). Mesuré :

| Poste | Mio |
|---|---:|
| Disponible avant la vague 0 (14 h 47) | 3 090 |
| Disponible après la vague 0 (14 h 50) | **5 148** (+2 058 ; échange 4 075 → 2 613) |
| − réserve | − 1 200 |
| = utilisable pour VHP après la vague 0 | **≈ 3 948** (et non 4 719) |
| Vague 1 attendue | 2 200 → **tient** |
| Disponible après la vague 1 (15 h 04) | **4 337** (SQL Server 757, plateforme-api 236, Keycloak 538) |
| = utilisable après la vague 1, réserve déduite | ≈ 3 137 |
| Croissance encore possible de SQL Server (tampon Express, 1 700 attendus contre 757 mesurés) | − ≈ 943 |
| = utilisable pour les vagues suivantes, au pire | **≈ 2 194** |
| Vagues 2 + 4 + 3a + 3b + vitrine attendues (§ 3) | 2 279 |

**Verdict mis à jour.** Sans la mémoire de vina-cms, l'ensemble « vagues 2, 4, 3a, 3b et vitrine » est **à la limite**
(≈ 85 Mio de manque au pire, si SQL Server remplit tout son tampon). Les vagues 2 et 4 tiennent largement ; 3a et 3b
se décident sur la mesure de fin de vague 2. Marges disponibles sans toucher à vina-cms : aucune ; avec accord,
`vina_analytics` (+238) ou `vina_rabbitmq` (+47), ou `MSSQL_MEMORY_LIMIT_MB` ramené à 1 536.

## 1 ter. Mesuré après la vague 2 (15 h 39, 08 § 9)

| Poste | Mio |
|---|---:|
| Disponible avant la vague 2 (15 h 14) | 4 346 |
| Disponible après la vague 2 | **3 796** (−550 ; 656 attendus) : Redis 4, portail-bff 229, console-bff 224 |
| − réserve | − 1 200 |
| = utilisable pour la suite | **2 596** |
| Vagues 4 (40) + 3a (1 205) + 3b (370) + vitrine (8) attendues | 1 623 |
| Marge | **≈ 973**, ou **≈ 30** si SQL Server prend encore ≈ 940 (762 mesurés) |

**Verdict.** Les vagues 4, 3a, 3b et la vitrine tiennent, sans marge au pire. Mesurer après 3a avant 3b ; les marges
de § 1 bis (analytics, rabbitmq, `MSSQL_MEMORY_LIMIT_MB`) restent les seules disponibles.

## 2. Besoin par composant

| Vague | Composant | Limite | Attendu | Remarque |
|---|---|---:|---:|---|
| 1 | `vhp-sql` (SQL Server 2022 Express) | 2 304 | 1 700 | `MSSQL_MEMORY_LIMIT_MB=2048` ; tampon Express plafonné à 1 410 Mo |
| 1 | `vhp-sql-init`, `vhp-plateforme-migration` | 256 / 512 | 0 | ponctuels : pic pendant la vague seulement |
| 1 | `vhp-plateforme-api` | 640 | 400 | |
| 1 | `vinasign-keycloak` (royaume `vhp` en plus) | 768 → 1 024 | + 100 | 512 mesurés aujourd'hui |
| | **Total de la vague 1** | | **2 200** | |
| 2 | `vhp-redis` | 64 | 16 | |
| 2 | `vhp-portail-bff` | 512 | 330 | |
| 2 | `vhp-console-bff` | 512 | 310 | |
| | **Total de la vague 2** | | **656** | cumul 2 856 |
| 3a | `vhp-kafka` | 640 | 450 | tas de 256 Mio ; plateforme-api recréée avec ses événements |
| 3a | absences-api, notification-api | 576 × 2 | 740 | |
| 3a | `vhp-courriel` (Mailpit) | 96 | 15 | Mailpit de VinaSign : 10 mesurés |
| 3b | audit-api | 576 | 370 | |
| 3c | document-api, `vhp-antivirus` (clamd), `vhp-stockage` (Azurite) | 576 + 1 024 + 128 | 370 + 750 + 40 | clamd mesuré à 709 sur l'hôte (Télésoin) ; Azurite de VinaSign : 11 |
| 3d | integration-api, patient-api | 576 × 2 | 740 | |
| | **Total de la vague 3** | | **3 475** | cumul 6 331 |
| 4 | Télésoin : adaptateur VHP dans l'API existante | 1 500 (inchangée) | + 40 | aucun conteneur nouveau |
| 5 | VinaMedic : base, Keycloak 26.8.2, api, web | 384 + 640 + 640 + 128 | 60 + 450 + 380 + 8 = 898 | GePS, PCI et Transport santé : 0, déjà en marche |
| 6 | Bancs : base PostgreSQL commune, index-patient, poussée, banc-hl7 | 256 + 512 × 3 | 60 + 320 + 300 + 300 = 980 | banc d'objets à la demande (128, transitoire) |
| 6 | `vhp-vitrine` | 64 | 8 | |
| | **Total de toute la solution** | | **≈ 8 257** | |

## 3. Verdict mémoire

**La solution complète NE TIENT PAS sur l'hôte actuel.** Il faut environ 8,3 Gio de plus, pour environ 4,7 Gio
utilisables après la vague 0, soit un manque d'environ 3,5 Gio. La somme des limites, environ 12,9 Gio, n'a pas à
tenir : les limites bornent chaque conteneur, mais ne sont pas réservées.

**Ce qui tient, dans l'ordre des vagues** (≈ 4 470 Mio sur 4 719, il reste ≈ 250 Mio) :

| Élément | Mio attendus |
|---|---:|
| Vague 1 | 2 200 |
| Vague 2 | 656 |
| Vague 4 (Télésoin en module) | 40 |
| Vague 3a : Kafka, absences-api, notification-api, Mailpit | 1 205 |
| Vague 3b : audit-api | 370 |
| Vitrine | 8 |

C'est assez pour le parcours de bout en bout **portail → module SAD** (06), qui n'a besoin que des vagues 1, 2 et 4.

**À différer, du moins utile au plus utile pour la démonstration :**

| Rang | Élément | Mio | Motif |
|---:|---|---:|---|
| 1 | Bancs index-patient, poussée, banc-hl7 (vague 6, sauf la vitrine) | 980 | outils d'essai, sans parcours de démonstration propre |
| 2 | integration-api et patient-api (3d) | 740 | ne servent qu'au flux HL7 et MLLP ; absents du parcours portail → SAD |
| 3 | VinaMedic (vague 5) | 898 | aucun palier OVH n'existe encore (B-07) : il faut de toute façon l'écrire |
| 4 | document-api avec son clamd et Azurite (3c) | 1 160 | le clamd seul coûte 750 |

**Pour tout déployer, trois voies sont possibles** (décision D-01) :

- **A. Augmenter la mémoire du VPS.** À 16 Gio, on gagne environ 4,3 Gio, d'où ≈ 9,0 Gio utilisables pour 8,3 de
  besoin : c'est juste, avec moins de 1 Gio de marge. À 24 Gio, c'est confortable. La gamme et le prix ne sont pas
  vérifiés ici : à confirmer dans l'espace client OVH.
- **B. Un second VPS** pour les vagues 5 et 6, avec VinaMedic et les bancs derrière le même `vina_nginx` par un
  relais. Il faut un second hôte à exploiter.
- **C. Rester sur l'hôte et différer** selon le classement ci-dessus, en ajoutant les arrêts facultatifs : +285 Mio
  pour analytics et rabbitmq. Le reste suit quand la mémoire le permet.

## 4. Disque

Les tailles des images sont des estimations, sauf celles déjà mesurées sur l'hôte ou en local (taille des jars). À
mesurer au `docker load` ou au `pull` de chaque vague (`docker system df`).

| Vague | Nouvelles images | Go |
|---|---|---:|
| 1 | `mssql/server:2022` ≈ 1,6 ; `eclipse-temurin:25-jre` ≈ 0,28 ; `plateforme-api` (jar de 52 Mo) ; `liquibase:5.0.4` ≈ 0,45 et la couche de migration | ≈ 2,4 |
| 2 | `redis:7.4-alpine` ≈ 0,04 ; portail-bff et console-bff (2 × jar de 42 Mo) | ≈ 0,13 |
| 3 | 6 couches d'API (jars de 53 à 89 Mo, ≈ 0,36) ; 6 couches de migration (≈ 0,1) ; `document-antivirus` ≈ 0,7 ; `apache/kafka:4.1.1` ≈ 0,4 ; Azurite 3.33.0 et Mailpit v1.21.8 **déjà présents** | ≈ 1,55 |
| 5 | VinaMedic api ≈ 0,8 (pci-api fait 796 Mo) ; web ≈ 0,1 ; `keycloak:26.8.2` ≈ 0,75 ; `postgres:17-alpine` déjà présent | ≈ 1,65 |
| 6 | `eclipse-temurin:21-jre` ≈ 0,27 ; 3 couches de jars ≈ 0,18 ; banc d'objets ≈ 0,15 ; vitrine ≈ 0,01 (base nginx déjà présente) | ≈ 0,6 |
| | **Total des images** | **≈ 6,3** |
| | Volumes : SQL Server ≈ 1,0 ; Kafka ≤ 0,5 ; PostgreSQL des bancs et de VinaMedic ≈ 0,25 ; Azurite et Redis ≈ 0 | ≈ 1,8 |
| | Journaux : 3 × 10 Mo × environ 25 conteneurs, au plus | ≤ 0,75 |
| | **Total au pire** | **≈ 8,9** |

**Verdict disque.** 20 Go sont libres, il en resterait environ 11 Go : l'hôte serait **occupé à 88 %**. Ça tient,
mais au-dessus du seuil de vigilance de 85 %.

Pour reprendre de la place sans `prune` et sur décision (D-12), on peut supprimer nommément :

- `vinasign/*:bfb6b81f0bc2`, la version précédente de VinaSign, qu'aucun conteneur n'utilise (≈ 1,1 Go) ;
- plus tard, les anciennes empreintes `telesoin-*` (≈ 1,3 Go), dès que `courante.precedente` n'est plus nécessaire
  au retour arrière.

Le volume `assnat_donnees-base` (35,6 Go) n'est pas touché par un `docker stop`.

Les images passent par `docker save | gzip | ssh … 'gunzip | docker load'`, en flux : aucune archive ne s'écrit sur
le disque de l'hôte.
