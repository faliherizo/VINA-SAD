# Relevé quotidien des horaires — guide de mise en place et d'exploitation

> Critère **17.6** du Devis (ajouté par l'addenda no 3), story US-622, décision [ADR-0230](adr/ADR-0230-releve-quotidien-des-horaires.md).
> Ce guide s'adresse à l'équipe TI de l'organisme qui installe le client de relevé, et à celle qui l'exploite. Il est
> fourni, avec le composant, pour toute la durée du contrat; il évolue dans le même changement que le format.

## 1. Ce que l'organisme obtient

Chaque jour, sans geste de quiconque, un composant installé **chez l'organisme** relève par l'API de Télésoin tous
les rendez-vous **en vigueur et planifiés** de son établissement — par défaut de la veille à J+14 — et les range
dans un dossier qu'il contrôle, en trois formes :

| Fichier | Pour qui | Lisible avec |
|---|---|---|
| `releve.json` | systèmes de l'organisme (format structuré, documenté par JSON Schema) | tout langage, `jq` |
| `releve.csv` | gestionnaires, plans de contingence | Excel, LibreOffice, tout tableur |
| `releve.html` | intervenants et coordination en mode dégradé | tout navigateur, **hors ligne**, imprimable |

Pour chaque rendez-vous : **date, heures** de début et de fin (heure de l'établissement et horodatage ISO 8601),
durée, statut (prévu, déplacé, suspendu, annulé), **équipe**, **intervenants affectés** (identifiant et nom),
**usager** et **adresse** de son lieu de prestation avec les indications d'accès, lieu prévu, service et mode, et les
**tâches associées** encore ouvertes de l'usager (libellé, échéance, état, personne assignée).

Le relevé ne dépend pas de Télésoin pour être lu : si la plateforme est indisponible, le dernier relevé réussi reste
dans `dernier/`, et les jours précédents dans `historique/`.

## 2. Le format `telesoin.releve-des-horaires` 1.0

- **Schéma publié** : `GET /api/externe/v1/releve/horaires/schema` (JSON Schema 2020-12); copie versionnée dans le
  code source, `telesoin-infrastructure/src/main/resources/releve/horaires-v1.schema.json`.
- **Champs d'en-tête** : `format` (toujours `telesoin.releve-des-horaires`), `version` (`1.0`), `etablissement`,
  `client` (le client OAuth2 qui a relevé), `produitLe` (UTC), `fuseau` (IANA), `fenetre` (`du`, `au`, inclus),
  `page` (`numero`, `taille`, `elements`, `total`, `pages`, `suivante`), `rendezVous` (liste).
- **Règle de version** : une version `1.x` n'ajoute que des champs facultatifs — un lecteur de la 1.0 lit la 1.x sans
  changement. Un retrait ou un changement de sens donne une version `2.0`, annoncée au moins six mois d'avance et servie
  à côté de la 1.x pendant cette période. Le client fourni refuse une version majeure qu'il ne connaît pas.
- **Exemple complet** : [`telesoin/outils/releve-des-horaires/exemple/releve-exemple.json`](../../../../telesoin/outils/releve-des-horaires/exemple/releve-exemple.json).
  Extrait d'un rendez-vous :

```json
{
  "identifiant": "6f1c0b8e-0000-4000-8000-000000000001",
  "date": "2026-12-12", "debut": "09:00", "fin": "09:45",
  "horodatageDebut": "2026-12-12T09:00:00-05:00", "horodatageFin": "2026-12-12T09:45:00-05:00",
  "dureeMinutes": 45, "statut": "PREVU", "libelleStatut": "Prévu",
  "equipe": { "identifiant": "3b7e9f20-…", "libelle": "Soutien à domicile — Secteur Nord" },
  "affectations": [ { "intervenant": "inf.jtremblay", "nom": "Julie Tremblay" } ],
  "usager": { "identifiant": "c4a1e2f3-…", "nom": "Tremblay", "prenom": "Louise",
    "adresse": { "enClair": "12, rue des Érables, Gaspé (Québec) G4X 1A1", "adresseCivique": "12, rue des Érables",
      "complement": null, "municipalite": "Gaspé", "province": "QC", "codePostal": "G4X 1A1",
      "indications": "Entrée arrière; sonner deux fois" } },
  "lieu": "Domicile",
  "service": { "code": "SOINS_INFIRMIERS", "libelle": "Soins infirmiers" },
  "mode": { "code": "PRESENCE", "libelle": "En présence" },
  "taches": [ { "identifiant": "e8d7c6b5-…", "libelle": "Rappeler la pharmacie",
    "echeance": "2026-12-12T00:00:00-05:00", "etat": "A_FAIRE", "assigneeA": "inf.jtremblay" } ]
}
```

- **CSV** : mêmes données, une ligne par rendez-vous, 21 colonnes (`identifiant`, `date`, `debut`, `fin`,
  `duree_minutes`, `statut`, `equipe`, `intervenants`, `noms_intervenants`, `usager_identifiant`, `usager_nom`,
  `usager_prenom`, `adresse`, `municipalite`, `code_postal`, `indications_d_acces`, `lieu`, `service_code`,
  `service`, `mode`, `taches`). UTF-8 avec marque d'ordre, point-virgule, CRLF, guillemets RFC 4180; plusieurs
  intervenants ou tâches tiennent dans une cellule, séparés par « | ». Une cellule qui commencerait par `=`, `+`, `-`
  ou `@` est précédée d'une apostrophe (protection contre l'injection de formules).

## 3. Les adresses de l'API

| Adresse | Réponse |
|---|---|
| `GET /api/externe/v1/releve/horaires?du=&au=&page=&taille=` | une page du relevé, JSON |
| `GET /api/externe/v1/releve/horaires.csv?du=&au=&page=&taille=` | la même page en CSV; en-têtes `X-Releve-Page`, `X-Releve-Pages`, `X-Releve-Total` |
| `GET /api/externe/v1/releve/horaires/schema` | le JSON Schema du format |

- `du`, `au` : dates ISO (`AAAA-MM-JJ`), au plus **93 jours**; absentes, la veille et J+14 (réglables côté plateforme :
  `TELESOIN_RELEVE_JOURS_AVANT`, `TELESOIN_RELEVE_JOURS_APRES`). `page` à partir de 0; `taille` de 1 à 5000 (1000 par
  défaut, `TELESOIN_RELEVE_TAILLE`). Lire les pages tant que `page.suivante` est vrai.
- Réponses d'erreur (`application/problem+json`) : **401** sans jeton valide (`WWW-Authenticate: Bearer`), **403**
  sans le scope `telesoin.horaires.relever` dans le jeton **et** accordé par l'établissement, **422** fenêtre
  invalide (bornes inversées, plus de 93 jours, page ou taille hors bornes), **429** au-delà du quota de l'API.
- La documentation OpenAPI de l'API (`/api/openapi`) décrit ces trois adresses sous l'étiquette « Relevé des
  horaires ».

## 4. Mise en place

### 4.1 Côté Télésoin (administration de l'établissement)

1. Chez l'émetteur OAuth2 de l'organisme (QR-29), créer un client confidentiel **`releve-des-horaires`**, flux
   « client credentials » seulement, audience `telesoin-api-externe`, scope facultatif `telesoin.horaires.relever`,
   jeton de 5 minutes. (Bac à sable : le royaume `telesoin-bac-a-sable` l'apporte déjà.)
2. Dans Télésoin, écran **Administration → Clients externes** : enregistrer le client `releve-des-horaires`, le
   rattacher à un **compte de service** de l'établissement (rôle partenaire seul) et cocher le seul scope
   **« Relever les horaires de rendez-vous en vigueur et planifiés »** (`telesoin.horaires.relever`).
3. La révocation, au même écran, coupe le relevé aussitôt, même si un jeton est encore valide.

### 4.2 Côté organisme : installer le client

Le composant est livré dans `telesoin/outils/releve-des-horaires/` (Node 22, aucune dépendance tierce) et en image de
conteneur.

**Conteneur (recommandé)**

```sh
docker build -t telesoin-releve-des-horaires:1.0 telesoin/outils/releve-des-horaires
install -d -m 0750 /srv/releves && chown 65532:65532 /srv/releves
printf '%s' '<secret du client>' > /srv/secrets/releve-des-horaires && chmod 0400 /srv/secrets/releve-des-horaires
cp telesoin/outils/releve-des-horaires/.env.exemple /srv/releve.env   # puis renseigner l'adresse de l'API et de l'émetteur
docker run -d --name releve-des-horaires --restart unless-stopped --read-only --cap-drop ALL \
  --security-opt no-new-privileges:true --env-file /srv/releve.env \
  -v /srv/secrets/releve-des-horaires:/run/secrets/releve-des-horaires:ro -v /srv/releves:/releves \
  telesoin-releve-des-horaires:1.0
```

**Sans conteneur** (Node 22 installé) : `node releve.mjs` en service (systemd, service Windows), ou
`node releve.mjs --une-fois` depuis cron ou le planificateur de tâches Windows. Le code de sortie vaut 0 après un
relevé déposé, 1 après un relevé manqué, 2 sur un réglage invalide.

### 4.3 Réglages

| Variable | Défaut | Rôle |
|---|---|---|
| `TELESOIN_RELEVE_API` | — (requis) | adresse de l'API externe, ex. `https://telesoin.organisme.qc.ca/api/externe/v1` |
| `TELESOIN_RELEVE_JETON_URL` | — (requis) | point de jetons de l'émetteur OAuth2 |
| `TELESOIN_RELEVE_CLIENT_ID` | — (requis) | `releve-des-horaires` |
| `TELESOIN_RELEVE_CLIENT_SECRET_FICHIER` | — | fichier du secret (préféré) |
| `TELESOIN_RELEVE_CLIENT_SECRET` | — | secret en variable, à défaut de fichier |
| `TELESOIN_RELEVE_SCOPE` | `telesoin.horaires.relever` | scope demandé |
| `TELESOIN_RELEVE_DOSSIER` | `/releves` | dossier de dépôt |
| `TELESOIN_RELEVE_HEURE` | `02:30` | heure du relevé quotidien (HH:MM) |
| `TELESOIN_RELEVE_FUSEAU` | `America/Toronto` | fuseau de cette heure |
| `TELESOIN_RELEVE_CONSERVATION_JOURS` | `30` | jours d'historique et de journal conservés |
| `TELESOIN_RELEVE_JOURS_AVANT` / `_APRES` | fenêtre de la plateforme | fenêtre relevée autour d'aujourd'hui (93 jours au plus) |
| `TELESOIN_RELEVE_TAILLE` | `1000` | rendez-vous par page |
| `TELESOIN_RELEVE_ESSAIS` | `5` | essais par appel sur erreur passagère |
| `TELESOIN_RELEVE_DELAI_INITIAL_MS` | `5000` | premier délai entre essais (doublé ensuite) |
| `TELESOIN_RELEVE_DELAI_DE_REPONSE_SECONDES` | `60` | délai maximal d'une réponse |
| `TELESOIN_RELEVE_PERMETTRE_HTTP` | — | `oui` pour un essai local en HTTP; https sinon exigé |

Une autorité de certification interne s'ajoute par `NODE_EXTRA_CA_CERTS=/chemin/ca.pem`. Un réglage invalide arrête
le client au démarrage, avec un message qui nomme la variable fautive.

## 5. Planification

- Le client tourne en continu et regarde l'heure chaque minute. Il relève **une fois par jour local** à
  `TELESOIN_RELEVE_HEURE`, et **en tout temps dès que le dernier relevé réussi a 24 heures** : un poste éteint la nuit
  ou une panne de Télésoin à 02 h 30 sont rattrapés au retour, sans intervention.
- Après un échec, il retente 15 minutes plus tard, jusqu'au succès; chaque appel reprend lui-même les erreurs
  passagères (coupure, délai, 429, 5xx) avec un délai croissant.
- Pour plus de fraîcheur, exécuter en plus `node releve.mjs --une-fois` (ou
  `docker exec releve-des-horaires node releve.mjs --une-fois`) aussi souvent que voulu : chaque exécution est un
  relevé complet, ajouté à l'historique.

## 6. Stockage et conservation

```
/releves/
  dernier/                        le plus récent relevé réussi (noms fixes, pour les raccourcis et les scripts)
    releve.json  releve.csv  releve.html  manifeste.json
  historique/2026-12-12T07-30-02Z/ chaque relevé, nommé par son instant UTC, avec les mêmes quatre fichiers
  etat.json                       dernier succès, dernier échec, cause, échecs consécutifs
  telesoin_releve.prom            métriques pour la supervision
  journal/2026-12-12.log          une ligne JSON par événement
```

- **Écriture d'un bloc** : chaque relevé s'écrit à côté puis se renomme; un lecteur ne voit jamais un fichier à moitié
  écrit. `manifeste.json` donne l'empreinte SHA-256 et la taille de chaque fichier, pour en prouver l'intégrité.
- **Conservation** : après chaque relevé réussi, l'historique et les journaux plus vieux que
  `TELESOIN_RELEVE_CONSERVATION_JOURS` sont retirés. Un relevé manqué ne retire rien.
- Le dossier se sauvegarde avec les autres données de l'organisme; il peut être un partage réseau ou un volume
  chiffré.

## 7. Sécurité

- **Données de santé** : le relevé contient le nom et l'adresse des usagers. Le dossier de dépôt est soumis à la même
  protection que les autres renseignements de santé de l'organisme : accès réservé (droits 0750, groupe de la
  coordination), volume chiffré au repos, sauvegarde chiffrée, durée de conservation conforme au calendrier de
  conservation de l'organisme. Les fichiers sont créés en mode 0640.
- **Secret du client** : dans un fichier monté en lecture seule (secret Docker ou Kubernetes, fichier 0400), jamais
  dans une image, un dépôt de code ou une ligne de commande. Le client ne journalise jamais le secret ni le jeton.
  Rotation : générer un nouveau secret chez l'émetteur, remplacer le fichier, redémarrer le conteneur; l'ancien secret
  est révoqué chez l'émetteur.
- **Moindre privilège** : le client n'a que le scope `telesoin.horaires.relever` et ne lit rien d'autre; son compte de
  service n'a que le rôle partenaire; l'établissement vient de son enregistrement, jamais d'un paramètre. Le conteneur
  tourne sans privilège, en lecture seule hors de `/releves`.
- **Traçabilité** : chaque relevé est consigné au journal d'utilisation de Télésoin (acte « Relevé des horaires par un
  système de l'organisme » : client, fenêtre, page, volume), consultable à l'écran du journal.
- **Transport** : https exigé; l'image n'embarque aucune dépendance tierce.

## 8. Supervision

- **Santé du conteneur** : l'image déclare une sonde `HEALTHCHECK` qui devient « unhealthy » si aucun relevé n'a réussi
  depuis 26 heures.
- **`etat.json`** : `dernierSucces`, `dernierResume` (établissement, fenêtre, nombre de rendez-vous),
  `dernierEchec`, `derniereCause`, `echecsConsecutifs`.
- **Prometheus** : exposer `telesoin_releve.prom` au collecteur « textfile » de node_exporter. Règle d'alerte
  suggérée :

```yaml
- alert: ReleveDesHorairesEnRetard
  expr: time() - telesoin_releve_dernier_succes_secondes > 26 * 3600
  for: 15m
  labels: { severite: majeure }
  annotations:
    resume: "Aucun relevé des horaires réussi depuis plus de 26 h"
```

- **Journal** : `journal/AAAA-MM-JJ.log` et la sortie standard du conteneur (`docker logs releve-des-horaires`), une
  ligne JSON par événement (`relevé déposé`, `essai manqué, reprise`, `relevé manqué`).

## 9. Procédure en cas de panne

| Situation | Ce qui se passe | Que faire |
|---|---|---|
| Télésoin indisponible | le client retente toutes les 15 min; `dernier/` garde le relevé de la veille | ouvrir `dernier/releve.html` ou `releve.csv`; aviser le soutien Télésoin (billet d'incident) |
| Relevé manqué depuis plus de 26 h (alerte) | `etat.json` donne la cause | voir les lignes suivantes selon la cause |
| `401` | secret refusé ou client inconnu de l'émetteur | vérifier le secret et le client chez l'émetteur; renouveler le secret (§ 7) |
| `403` | scope absent du jeton ou non accordé, client révoqué | vérifier l'écran « Clients externes » (scope coché, client actif) et le scope facultatif chez l'émetteur |
| `422` | fenêtre réglée invalide | corriger `TELESOIN_RELEVE_JOURS_AVANT` / `_APRES` (93 jours au plus) |
| `Format inattendu` | Télésoin sert une version majeure plus récente | installer le client de la version correspondante (livré avec la version de Télésoin) |
| Disque plein | l'écriture échoue, rien n'est remplacé | libérer de l'espace ou réduire la conservation; le relevé suivant rattrape |

Tant que la panne dure, `dernier/` et `historique/` restent lisibles sans Télésoin; le HTML s'imprime pour les
tournées.

## 10. Démonstration (bac à sable)

Sur la pile de démonstration, la surcharge `docker-compose.releve.yml` lance le client contre l'API et l'émetteur du
bac à sable :

```sh
# .env : TELESOIN_API_EXTERNE_EMETTEUR=http://localhost:8180/realms/telesoin-bac-a-sable
#        TELESOIN_API_EXTERNE_CLES=http://emetteur-de-jetons:8080/realms/telesoin-bac-a-sable/protocol/openid-connect/certs
docker compose -f docker-compose.yml -f docker-compose.releve.yml --profile emetteur up -d
# Écran « Clients externes » : enregistrer « releve-des-horaires », scope « Relever les horaires… »
docker compose -f docker-compose.yml -f docker-compose.releve.yml exec releve-des-horaires node releve.mjs --une-fois
ls releves/dernier/   # releve.json  releve.csv  releve.html  manifeste.json
```

## 11. Preuves

- Essais de la plateforme : domaine et application (100 % lignes et branches), BDD d'application
  (`releve-des-horaires.feature`, 7 cas) et de points d'entrée sur PostgreSQL (10 cas, US-622), contrat JPA sur
  PostgreSQL et SQL Server, jeton réel du Keycloak de bac à sable (`ApiExterneSurKeycloakTest`).
- Essais du client : `telesoin/outils/releve-des-horaires/essayer.sh` (66 essais, porte de couverture par fichier).
- Bout en bout : `telesoin-ui/e2e/scenarios/releve-des-horaires.spec.ts` — scope coché à l'écran, page HTML vérifiée
  par axe-core et sans superposition aux largeurs 360, 390, 768, 1280 et 1680 px.
