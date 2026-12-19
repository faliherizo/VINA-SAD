# 05 — Chaîne de livraison par paliers : dev, preprod, prod

> Décision : **ADR-0162**. Sécurité de la chaîne : [`06-devsecops-ci-cd.md`](06-devsecops-ci-cd.md). Secrets et
> Entra ID : [`07-secrets-et-configuration-entra-id.md`](07-secrets-et-configuration-entra-id.md). Cibles :
> [`04-azure-aks.md`](04-azure-aks.md) (production) et [`01-ovh-vps.md`](01-ovh-vps.md) (démonstration).
>
> État au 2026-11-28 : la logique (`telesoin/deploiement/pipeline/`) est essayée — 168 essais, 100 % des lignes; les
> deux orchestrateurs sont écrits et analysés (actionlint, shellcheck) mais **n'ont jamais été exécutés** : ni GitHub
> ni Azure DevOps n'ont reçu les réglages du § 3 et du § 4, aucun abonnement ni locataire réel n'existe (⛔).

## 1. Les paliers

| Palier | Rôle | Référence admise | Approbation humaine | Exige | Environnement déclaré | Azure | OVH |
|---|---|---|---|---|---|---|---|
| **dev** | développement, essais unitaires et d'intégration sur une pile réelle | `develop`, `main`, `vX.Y.Z` | non | — | `developpement` | grappe dev, `values-dev.yaml` | `~/telesoin-dev`, projet `telesoin-dev` |
| **preprod** | répétition de la mise en production | `main`, `vX.Y.Z` | **oui** | attestation **dev** de chaque empreinte | `recette` | grappe preprod, `values-preprod.yaml` | `~/telesoin-preprod`, projet `telesoin-preprod` |
| **prod** | service (Azure) — démonstration (OVH) | `vX.Y.Z` **signée** | **oui** | attestation **preprod** + étiquette signée | `production` | grappe prod, `values-production.yaml` | `~/telesoin`, projet `telesoin` (serveur existant) |

Déclenchement :

| Événement | Paliers |
|---|---|
| poussée sur `develop` | dev |
| poussée sur `main` | dev → preprod |
| étiquette `vX.Y.Z` | dev → preprod → prod |
| manuel (GitHub `workflow_dispatch`, Azure DevOps « Exécuter ») | de « depuis » à « jusqu'à », cible au choix, manifeste existant facultatif |

Un palier que la référence ne peut pas atteindre (par exemple `develop` jusqu'à `prod`) est refusé **au premier
job**, avant toute construction : personne n'est appelé à approuver une demande vouée au refus.

## 2. Le déroulement

```mermaid
flowchart LR
  subgraph G["Gabarits communs (une fois par version)"]
    P[Paramètres<br/>livraison.mjs parametres] --> Q[Qualité de la chaîne<br/>essais, actionlint, shellcheck,<br/>chart, compositions]
    P --> C[Construction et essais<br/>API : construction → unitaires,<br/>intégration ×3, BDD → couverture;<br/>Karma]
    P --> S[Porte de sécurité<br/>Trivy, npm audit, DC, ZAP]
    P --> I[Images<br/>construites une fois,<br/>poussées par empreinte]
    I --> SG[Analyse et signature<br/>Trivy des images, cosign,<br/>SBOM + provenance]
  end
  I -->|manifeste par empreinte,<br/>sans attendre les contrôles| D1
  subgraph DEV["Palier dev"]
    D1[Porte de promotion] --> D2[Déploiement] --> D3[Essai de fumée] --> D4[Attestation « dev »]
  end
  D4 --> A1{{Approbation humaine<br/>environnement preprod}}
  Q & C & S & SG -->|tous réussis| A1
  A1 --> PP1
  subgraph PRE["Palier preprod"]
    PP1[Porte : attestation dev<br/>de chaque empreinte] --> PP2[Déploiement] --> PP3[Essai de fumée] --> PP4[Attestation « preprod »]
  end
  PP4 --> A2{{Approbation humaine<br/>environnement prod<br/>étiquettes v* seulement}}
  A2 --> PR1
  subgraph PROD["Palier prod"]
    PR1[Porte : étiquette signée +<br/>attestation preprod] --> PR2[Déploiement] --> PR3[Essai de fumée] --> PR4[Attestation « prod »]
  end
  D3 -. échec .-> R[Retour arrière automatique]
  PP3 -. échec .-> R
  PR3 -. échec .-> R
```

**Chemin rapide vers dev.** Les images se construisent et se poussent dès les paramètres calculés (~10 min), et le
palier dev — qui ne demande aucune preuve — se déploie aussitôt. La qualité de la chaîne, la construction et les essais,
la porte de sécurité (~30 min) et l'analyse et la signature des images (`gabarit-analyse-et-signature.yml`) tournent en
même temps, **indépendamment** du déploiement de dev : leur échec ne retire pas dev, il **bloque preprod et prod**, qui
les exigent tous réussis. Avant ce découpage (2026-12-07), dev attendait la porte de sécurité puis les images, soit
environ 45 minutes par livraison.

Le gabarit « Construction et essais » découpe l'API en étapes (ADR-0183) : **construction** (compilation et
empaquetage, sans essais), puis en parallèle **essais unitaires** (profil `essais-unitaires`), **essais d'intégration**
en trois tranches (profil `essais-integration`, PostgreSQL et services réels) et **scénarios BDD** (profil
`essais-bdd`); enfin la **porte de couverture** réunit leurs données JaCoCo et applique les seuils de
`telesoin-couverture`, inchangés (agrégé, domaine 100 %, chaque classe ≥ 96 %). L'interface garde sa tâche Karma. En
local, `mvn verify` reste la passe complète.

Dans chaque palier, le gabarit de déploiement fait, dans cet ordre :

1. **Porte de promotion** (`livraison.mjs promouvoir`) : référence admise par le palier; pour prod, `git verify-tag`
   contre `telesoin/deploiement/pipeline/signataires-autorises`; pour preprod et prod, `cosign verify-attestation` de
   chaque image — une attestation `palier-franchi/v1` du palier **immédiatement inférieur**, de la **même version**,
   signée par l'identité attendue. Faute de preuve lisible, arrêt : rien n'est touché.
2. **Déploiement** (`livraison.mjs deployer`) sur la cible (§ 5, § 6).
3. **Essai de fumée** par l'adresse publique du palier : `/connexion` rend l'application; `/assets/configuration.json`
   annonce la **version promue** et l'**environnement du palier** (preuve que la nouvelle interface répond); `/api/session`
   répond sans erreur de serveur (le relais vers l'API fonctionne). Douze essais, dix secondes d'écart.
4. **Retour arrière** si 2 ou 3 échoue (§ 7), puis échec du job.
5. **Attestation** (`livraison.mjs attester`), job distinct : seule cette étape écrit au registre.

## 3. Réglages GitHub (⛔ à faire dans le dépôt)

Les approbations ne peuvent pas être déclarées dans un YAML : *Settings › Environments*.

| Environnement | Relecteurs requis | Empêcher l'auto-approbation | Branches et étiquettes de déploiement | Variables | Secrets |
|---|---|---|---|---|---|
| `construction` | — | — | `develop`, `main`, `v*` | `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID` (identité de construction, si ACR) | — |
| `dev` | — | — | `develop`, `main`, `v*` | voir ci-dessous | voir ci-dessous |
| `preprod` | **≥ 1 personne habilitée** (exploitation) | **oui** | `main`, `v*` | idem | idem |
| `prod` | **≥ 2 personnes habilitées** (exploitation + responsable de la sécurité) | **oui** | **`v*` seulement** | idem | idem |

Variables et secrets **par environnement** de palier :

| Nom | Genre | Cible | Contenu |
|---|---|---|---|
| `TELESOIN_ADRESSE_PUBLIQUE` | variable | toutes | `https://<nom public du palier>` (essai de fumée, lien de l'environnement) |
| `AZURE_CLIENT_ID`, `AZURE_TENANT_ID`, `AZURE_SUBSCRIPTION_ID` | variables | Azure (et ACR) | identité de livraison du palier (`configurer-entra`, doc 07) — **aucun secret Azure** |
| `TELESOIN_AKS_GROUPE`, `TELESOIN_AKS_NOM` | variables | Azure | groupe de ressources et grappe du palier : sorties Terraform de `deploiement/azure/` (ADR-0277), posées par `livraison.mjs grappe-azure --sorties <terraform output -json> --format github\|azure-devops` |
| `TELESOIN_VALEURS_ABONNEMENT` | secret | Azure | fichier de valeurs de l'abonnement (YAML : identifiants, noms, plans d'adressage — doc 04 § 3) |
| `TELESOIN_OVH_HOTE`, `TELESOIN_OVH_UTILISATEUR`, `TELESOIN_OVH_PORT` | variables | OVH | hôte, compte de déploiement (non root, groupe `docker`), port SSH |
| `TELESOIN_OVH_KNOWN_HOSTS` | variable | OVH | empreinte d'hôte **épinglée** (`ssh-keyscan -t ed25519 <hôte>`, vérifiée hors bande contre la console OVH) |
| `TELESOIN_OVH_CLE_SSH` | secret | OVH | clé privée ed25519 **propre au palier**, sans phrase de passe, autorisée sur l'hôte pour ce seul compte |
| `TELESOIN_OVH_RACINE`, `TELESOIN_OVH_PROJET`, `TELESOIN_OVH_NGINX` | variables (facultatives) | OVH | défauts du tableau du § 1 et `vina_nginx` |
| `TELESOIN_ENVIRONNEMENT_SERVI` | variable (facultative) | dev seulement | environnement que l'application déployée déclare s'il diffère de celui du palier — `production` sur la démonstration OVH, qui masque ainsi le bandeau « données non réelles »; refusée à preprod et prod |
| `TELESOIN_REGISTRE_UTILISATEUR`, `TELESOIN_REGISTRE_JETON` | variable, secret (facultatifs) | OVH avec ACR | jeton ACR **de tirage seul** (scope map `content/read`); avec GHCR, le jeton de lecture de l'exécution suffit |

Au niveau du dépôt : variables `TELESOIN_CIBLE` (`azure` ou `ovh`, défaut `ovh` : la démonstration tourne sur OVH tant que l'hébergeur de production, Azure, n'est pas en place) et `TELESOIN_REGISTRE` (vide :
`ghcr.io/<dépôt>`; sinon `<nom>.azurecr.io`). Règle de protection des étiquettes `v*` (*Rules › Rulesets* : création
réservée aux mainteneurs, signatures exigées) et de `main` / `develop` (demande de fusion, vérifications requises :
« Qualité de la chaîne », « Sécurité »).

## 4. Réglages Azure DevOps (⛔ à faire dans le projet)

`azure-pipelines.yml` (racine) et `.azure-pipelines/gabarits/` : mêmes étapes, mêmes commandes.

| Élément | Nom | Réglage |
|---|---|---|
| Environnements | `telesoin-dev`, `telesoin-preprod`, `telesoin-prod` | *Approbations et vérifications* : `preprod` ≥ 1 approbateur, `prod` ≥ 2, « l'auteur ne peut pas approuver »; *Contrôle de branche* : `refs/heads/main`, `refs/tags/v*` (preprod), `refs/tags/v*` (prod) |
| Connexions de service (Azure Resource Manager, **fédération d'identité de charge de travail**) | `telesoin-azure-dev`, `telesoin-azure-preprod`, `telesoin-azure-prod`, `telesoin-construction` | création « manuelle » sur les inscriptions produites par `configurer-entra` (émetteur et sujet affichés par Azure DevOps à reporter dans la configuration, doc 07 § 3) |
| Groupe de variables commun | `telesoin-livraison` | `TELESOIN_REGISTRE` (`<nom>.azurecr.io`), `TELESOIN_CIBLE`, `TELESOIN_COSIGN_CLE` (`azurekms://<coffre>.vault.azure.net/telesoin-attestations`), `NVD_API_KEY` (secret, peut être vide **mais doit exister**) |
| Groupes par palier | `telesoin-dev`, `telesoin-preprod`, `telesoin-prod` | mêmes noms que le § 3; `TELESOIN_REGISTRE_JETON` **doit exister** (vide si inutile : une variable absente resterait le texte « $(…) ») — idéalement reliés au Key Vault du palier |
| Fichiers sécurisés | `telesoin-attestations.pub`, `telesoin-valeurs-<palier>.yaml`, `telesoin-ovh-<palier>.cle` | clé publique des attestations (`cosign public-key --key azurekms://…`), valeurs de l'abonnement, clé SSH; autoriser le pipeline à les lire |

## 5. Cible Azure (AKS)

- **Une grappe par palier**, espace de noms `telesoin` (les noms des objets et des certificats internes sont fixes,
  ADR-0136), abonnements distincts (09_deploiement § 9.1).
- `az aks get-credentials` puis `kubelogin convert-kubeconfig -l azurecli` (grappe sans comptes locaux), puis :

  ```bash
  helm upgrade --install telesoin deploiement/kubernetes/telesoin --namespace telesoin --atomic --wait --timeout 20m \
    --history-max 10 -f values-<palier>.yaml -f <valeurs de l'abonnement> \
    --set-string images.registre=<registre> --set-string version=<version> \
    --set-string images.api.empreinte=sha256:… --set-string images.ui.empreinte=sha256:… \
    --set-string images.outillageBase.empreinte=sha256:…
  ```
- `--atomic` rétablit la version précédente si l'installation échoue (migrations comprises : le travail de migration est
  un crochet `pre-upgrade`); si l'essai de fumée échoue après une installation réussie : `helm rollback telesoin`.
- Vérifier sans abonnement : `telesoin/outils/kubernetes/verifier-le-chart.sh --sans-grappe` rend et valide les cinq
  jeux de valeurs (production, preprod, dev, démonstration, local), et l'image par empreinte.

## 6. Cible OVH (Compose) — hypothèses et préparation

**Hypothèses** (assumées, à confirmer par l'exploitation) :

- un seul hôte, celui de la démonstration (`telesoin.vinaitsolution.com`); **prod sur OVH = le serveur de
  démonstration existant**, jamais des données réelles (ADR-0133);
- dev et preprod peuvent cohabiter avec lui **si la mémoire le permet** : les limites de la surcharge OVH totalisent
  ≈ 3,4 Gio par pile (API 1,5 Gio, base, média, entrepôt 512 Mio chacun, coffre 256 Mio, interface 128 Mio), antivirus
  en sus (doc 01 § 2.1) — sinon preprod va sur Azure (recommandé);
- un dossier, un projet Compose, un réseau de contact avec `vina_nginx` et des ports par palier
  (`preparer-le-palier.sh`, tableau en tête du script); un nom public et un bloc nginx par palier (doc 01 § 10.4);
- les ports UDP du média des paliers dev et preprod ne sont pas annoncés correctement par LiveKit (il annonce 30300) :
  les appels vidéo n'y sont pas garantis.

**Préparation unique d'un palier**, sur l'hôte, par l'exploitation (jamais par la chaîne : les secrets y naissent) :

```bash
# 1. Compte de déploiement : non root, membre du groupe docker, clé publique du palier seule dans authorized_keys.
# 2. Le script de préparation (porté une fois sur l'hôte, ou depuis une livraison précédente) :
deploiement/ovh/preparer-le-palier.sh preprod preprod.telesoin.exemple <IP publique>   # → ~/telesoin-preprod/.env (0600)
# 3. Première livraison du palier par la chaîne : elle dépose la composition et démarre le coffre, scellé et vierge;
#    l'API l'attend et n'est donc pas « healthy » — échec ATTENDU, sans retour arrière (premier déploiement).
#    Initialisation UNIQUE du coffre, depuis la livraison déposée :
cd ~/telesoin-preprod/courante
TELESOIN_COMPOSE="docker compose -p telesoin-preprod --project-directory . --env-file ../.env --env-file ../.env.livraison \
  -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml -f deploiement/ovh/docker-compose.livraison.yml \
  --profile auto-heberge" deploiement/ovh/initialiser-le-coffre-de-cles.sh ~/sequestre/telesoin-preprod-cles.json
#    ajouter TELESOIN_CLES_PART_DE_DESCELLEMENT au .env du palier, ranger le séquestre HORS du serveur (doc 01 § 7.2),
#    puis relancer la livraison : le coffre se descelle, l'API démarre.
# 4. Relais central : joindre vina_nginx au réseau telesoin-preprod_partage, ajouter le bloc du nom public (doc 01 § 10).
```

Le serveur de démonstration existant (`~/telesoin`, projet `telesoin`) garde son `.env` : la chaîne ajoute à côté
`versions/`, `courante`, `.env.livraison`, `sauvegardes/`. Les volumes (`donnees-cles`, `donnees-documents`, base) sont
ceux du projet `telesoin` : inchangés. Sa **première** livraison par la chaîne n'a pas de livraison précédente à
rétablir : en cas d'échec, retour arrière manuel du doc 01 § 15 (le vidage pris à l'étape 4 est là).

**Ce que fait la chaîne sur l'hôte**, une commande SSH à la fois (`StrictHostKeyChecking=yes`, `BatchMode`, clé
seule) :

1. `.env` du palier présent, sinon arrêt (« palier non préparé »);
2. paquet de composition (`git archive` de `docker-compose.yml`, `deploiement/`, `outils/`, `media/`) déposé dans
   `versions/<version>-<horodatage>/`;
3. `docker login` par l'entrée standard (jeton de lecture éphémère), `docker pull` de chaque **empreinte**,
   `docker logout`;
4. si la base du projet tourne (trouvée par les étiquettes de Compose : un serveur mis en place à la main est donc
   sauvegardé dès la première livraison) : `pg_dump -Fc` dans `sauvegardes/avant-<version>-<horodatage>.dump` (non
   vide, sinon arrêt **avant** tout changement); si une livraison précédente existe, mémorisation de `.env.livraison`
   et du lien `courante`;
5. écriture de `.env.livraison` (empreintes, version), bascule du lien `courante`;
6. `docker compose … up -d --no-build --remove-orphans` (surcharges production **et** livraison, profil
   `auto-heberge`) — **jamais** `down`, **jamais** `-v`;
7. santé : `api` et `ui` « healthy » (60 sondes de 10 s);
8. `docker exec vina_nginx nginx -t && … nginx -s reload` (l'adresse des conteneurs recréés a changé);
9. essai de fumée public; échec → retour arrière (§ 7); réussite → ménage (trois livraisons gardées).
   Le ménage retire aussi les images de Télésoin qu'aucune livraison courante ou précédente d'aucun palier de l'hôte
   ne désigne (`docker rmi` sans forcer; rien n'est retiré si aucune livraison n'est lisible) : chaque livraison tire
   environ 1,3 Go, et le disque de l'hôte partagé avait atteint 97 % le 2026-12-10.

## 7. Promouvoir, revenir en arrière

**Promouvoir une version déjà construite** (sans reconstruire) : GitHub *Actions › Livraison par paliers › Run
workflow*, sur l'**étiquette** de la version, `depuis` = `preprod`, `jusqu'à` = `prod`, `manifeste` = le
`manifeste.json` de l'artefact `images-<version>` de l'exécution d'origine. Azure DevOps : *Exécuter*, mêmes
paramètres. La porte exige les attestations : une empreinte qui n'a pas franchi preprod n'atteint pas prod.

**Retour arrière automatique** (décision commune, `retour-arriere.mjs`) :

| Constat | Azure | OVH |
|---|---|---|
| installation en échec | déjà fait par `helm --atomic` | images et composition précédentes, `up -d`, santé |
| services pas sains | déjà fait par `helm --atomic --wait` | idem |
| essai de fumée ou relais en échec | `helm rollback telesoin` | idem |
| premier déploiement du palier | impossible — dit dans le journal | impossible — dit dans le journal |

Il ramène les **images et la composition**, jamais la **base** ni le **coffre de clés** : les migrations sont
compatibles sur deux versions (09 § 9.3), une image plus ancienne que la base démarre.

**Retour arrière manuel** vers une version plus ancienne : relancer la promotion de son manifeste (ci-dessus) depuis
son étiquette. Si la base doit revenir aussi (migration incompatible), sur OVH : arrêter l'API, restaurer
`sauvegardes/avant-<version>-<horodatage>.dump` (`pg_restore --clean`, doc 01 § 14.1), redéployer; sur Azure : restauration
à un instant donné du Flexible Server (procédure de l'exploitation).

## 8. Vérifier sur le poste

```bash
cd telesoin
node --test 'deploiement/pipeline/*.test.mjs'                          # 168 essais
node deploiement/pipeline/livraison.mjs parametres --format github --evenement poussee \
  --reference refs/tags/v1.2.3 --commit "$(git rev-parse HEAD)" --depot vina/soins-virtuel
node deploiement/pipeline/livraison.mjs configurer-entra --configuration deploiement/pipeline/configuration-entra.exemple.json --simulation
outils/kubernetes/verifier-le-chart.sh --sans-grappe
outils/verifier-compose.sh
cd .. && actionlint && python3 telesoin/deploiement/pipeline/verifier-azure-devops.py azure-pipelines.yml .azure-pipelines/gabarits/*.yml
```

## 9. Ce qui n'a pas été validé (⛔)

- Aucune exécution réelle des workflows GitHub ni du pipeline Azure DevOps (actions tierces, permissions, environnements,
  approbations, sorties entre jobs et étapes) — seulement l'analyse statique.
- Aucun déploiement réel : ni AKS (pas d'abonnement), ni hôte OVH par la chaîne (le dépôt d'une livraison, `pg_dump`,
  la bascule et le retour arrière sont essayés contre un hôte simulé).
- Signature et attestation cosign, provenance, lecture des attestations depuis GHCR ou l'ACR : jamais exécutées.
- `configurer-entra` et `amorcer-les-secrets` : seulement en `--simulation` (aucun locataire).
