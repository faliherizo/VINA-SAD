# ADR-0162 — Livraison par paliers (dev, preprod, prod) avec approbation humaine, sur Azure et OVH, par gabarits

- **Statut** : Accepté — logique livrée et éprouvée par essais (168 essais, 100 % des lignes); orchestrateurs écrits et
  analysés (actionlint, shellcheck), **jamais exécutés** sur GitHub ni Azure DevOps; aucun locataire ni abonnement réel
  (voir « Ce qui reste externe »)
- **Date** : 2026-11-28
- **Exigences** : Devis 13.11, 16.3, 16.4, 16.5 (chaîne de livraison sûre), 13.14 (environnements distincts), 16.12
  (nature de l'environnement); 09_deploiement § 9.3 (construites une fois, promues sans reconstruction; retour arrière
  en moins de 10 min)
- **S'appuie sur** : ADR-0046 (nomenclature), ADR-0086 (environnement déclaré), ADR-0106 (porte de sécurité du poste),
  ADR-0133 (Azure en production, OVH en démonstration), ADR-0136 (chart Helm), ADR-0158 (fédération Entra ID),
  ADR-0161 (coffre et entrepôt auto-hébergés)
- **Documents** : `docs/deploiement/05-pipeline-par-paliers.md`, `06-devsecops-ci-cd.md`,
  `07-secrets-et-configuration-entra-id.md`

## Contexte et problème

Le dépôt n'avait qu'un workflow d'analyse (nomenclature, porte de sécurité). Aucune chaîne ne construisait, ne
déployait ni ne promouvait une version : le serveur OVH était mis à jour à la main (incident du 2026-11-27, ADR-0161),
la production Azure n'avait aucun chemin d'arrivée. Il fallait :

- trois paliers — **dev** (développement et essais unitaires), **preprod**, **prod** — et une **approbation humaine**
  pour monter au-dessus de dev;
- les **deux** cibles : Azure (AKS, production du client) et OVH (Compose, démonstration);
- un **orchestrateur** qui n'enchaîne que des **gabarits**, et l'orchestrateur du client (Azure DevOps) autant que
  celui du dépôt provisoire (GitHub);
- ce qu'il faut côté DevOps pour les **secrets** et la configuration d'**Entra ID**, par palier.

## Facteurs de décision

- Une décision de livraison (promotion, retour arrière) doit être **essayée** comme du code, pas relue dans un YAML.
- Les deux orchestrateurs doivent se comporter **identiquement** : une règle écrite deux fois diverge.
- **Construite une fois, promue par empreinte** : ce qui arrive en production est l'octet près ce qui a passé preprod.
- Aucun secret Azure stocké (fédération), aucun secret affiché, aucune valeur d'identifiant inventée.
- L'hôte OVH est partagé (`vina_nginx`), son coffre ne doit jamais être effacé (`down -v` interdit).

## Décision

1. **Logique dans `telesoin/deploiement/pipeline/`** (Node 22, sans dépendance) : `livraison.mjs` (registre de
   commandes `parametres`, `promouvoir`, `deployer`, `attester`, `verifier-apres-deploiement`, `configurer-entra`,
   `amorcer-les-secrets`), domaine pur (`paliers`, `manifeste`, `promotion`, `retour-arriere`, `parametres`), ports et
   adaptateurs (`executeur` : processus ou simulation), cibles (`azure`, `ovh`). Les orchestrateurs n'appellent que
   lui; leurs YAML ne portent aucune règle.
2. **Paliers** : dev depuis `develop`, `main` ou une étiquette; preprod depuis `main` ou une étiquette; prod depuis une
   étiquette `vX.Y.Z` **signée** (SSH, `git verify-tag` contre `signataires-autorises`, vide = refus). Un palier
   inatteignable par la référence est refusé **avant** toute construction ou approbation.
3. **Preuve de palier** : après l'essai de fumée réussi, une attestation in-toto (`palier-franchi/v1`) est signée et
   attachée à chaque empreinte (cosign; sans clé sur GitHub, identité du gabarit de déploiement sur `develop`, `main`
   ou une étiquette; clé du Key Vault sur Azure DevOps). La porte de promotion exige celle du palier **immédiatement
   inférieur**, même version, pour **chaque** image : on ne saute pas de palier, et la preuve survit à l'exécution.
4. **Approbation humaine** : environnements GitHub `preprod` et `prod` (relecteurs requis, auto-approbation interdite,
   `prod` limité aux étiquettes `v*`) et environnements Azure DevOps `telesoin-preprod`, `telesoin-prod`
   (approbations, contrôle de branche). Posés dans les réglages — un YAML ne le peut pas.
5. **Azure** : une grappe AKS par palier, `helm upgrade --install --atomic`, valeurs `values-dev.yaml`,
   `values-preprod.yaml`, `values-production.yaml` (reprise pour prod plutôt que dupliquée), puis celles de
   l'abonnement (hors dépôt); images par **empreinte** (`images.*.empreinte`, ajout au chart). Essai de fumée en échec :
   `helm rollback`.
6. **OVH** : SSH à empreinte d'hôte épinglée, un dossier et un projet Compose par palier, paquet de composition
   (`git archive`), tirage par empreinte (surcharge `docker-compose.livraison.yml`), `pg_dump` avant, santé, `nginx -t`
   puis rechargement, **retour arrière automatique** (images et composition précédentes; base et coffre inchangés).
   Les secrets du palier naissent sur l'hôte (`preparer-le-palier.sh`) et n'en sortent pas.
7. **Entra ID et secrets** : `configurer-entra` (idempotent, `--simulation`) — identité de livraison par palier,
   fédérée à GitHub (environnement) et Azure DevOps (connexion de service), droits limités à SA grappe; identité de
   construction (AcrPush, signature); trois identités de charge de travail fédérées à leurs comptes de service, lecture
   de leurs seuls secrets; inscription de fédération par établissement — locataire unique, URI de retour exacte,
   `openid` seul, **aucun rôle d'application** (les rôles vivent dans Télésoin, ADR-0007, ADR-0158), affectation
   requise, secret client versé directement au Key Vault. `amorcer-les-secrets` : secrets du palier tirés et versés
   par l'entrée standard, rotation nommée (refusée pour les mots de passe de la base).

## Options écartées

| Option | Raison du rejet |
|---|---|
| Règles écrites dans chaque YAML (GitHub et Azure DevOps) | deux copies qui divergent, et aucun essai possible d'une condition `if:` |
| Un seul orchestrateur (GitHub seulement) | le client exploite Azure DevOps; GitHub n'est qu'un dépôt public provisoire |
| Reconstruire à chaque palier (étiquette `:1.2.3` tirée partout) | ce qui arrive en production ne serait pas ce qui a été essayé; une étiquette se déplace |
| Promotion prouvée par l'historique de l'exécution (`needs:`) seulement | ne vaut pas pour une promotion relancée plus tard ni depuis l'autre orchestrateur; aucune trace dans le registre |
| Script de déploiement exécuté sur l'hôte OVH (décision distante) | non essayable ici; Node absent de l'hôte; la décision de retour arrière doit être la même que sur Azure |
| `docker compose down` puis `up` à chaque livraison | coupure inutile; un `down -v` par erreur efface le coffre de clés (ADR-0161) |
| Secret Azure (principal de service à secret) dans l'orchestrateur | secret durable à faire tourner et à protéger; la fédération OIDC n'en a pas |
| Rôles d'application Entra ID mappés aux rôles Télésoin | Télésoin fait foi pour les rôles (ADR-0007, ADR-0158); deux sources d'habilitation divergent |
| Terraform / Bicep pour Entra ID et les identités | outil et état de plus à héberger; `az` suffit à l'idempotence ici, et l'infrastructure en code de l'abonnement reste à l'exploitation (09 § 9.4) |
| `values-prod.yaml` copie de `values-production.yaml` | doublon : deux fichiers de production qui divergent |

## Conséquences

- ✅ Une version suit `develop → dev`, `main → preprod`, `vX.Y.Z → prod`, avec deux approbations humaines et une
  étiquette signée, sur l'une ou l'autre cible, par l'un ou l'autre orchestrateur, avec les mêmes règles.
- ✅ Retour arrière automatique sur les deux cibles; un vidage de la base précède chaque mise à jour OVH.
- ✅ Les poussées sur `develop`, `main` et les étiquettes passent par l'orchestrateur : la porte de sécurité y est
  appelée comme gabarit, une seule fois (elle garde demandes de fusion, lundi et lancement manuel).
- ⚠️ La qualité de la chaîne bloque désormais aussi sur `actionlint` et `shellcheck` : deux avertissements anciens ont
  été corrigés (`SC2155` dans le workflow de sécurité, `SC2206` dans `verifier-le-chart.sh`).
- ⚠️ **OVH** : dev et preprod sur l'hôte de démonstration partagent sa mémoire; les ports UDP du média d'un palier
  autre que prod ne sont pas annoncés correctement (LiveKit annonce 30300) — appels vidéo non garantis hors prod sur
  OVH. Preprod est faite pour Azure.
- ⚠️ La vérification du palier ne voit que ce que l'adresse publique sert (page, version, environnement, relais vers
  l'API) : elle ne remplace pas les essais E2E de la pile réelle.
- ⚠️ La liste `signataires-autorises` est vide : **aucune** livraison en production n'est possible tant qu'une clé
  publique habilitée n'y est pas ajoutée par demande de fusion revue.

## Ce qui reste externe (⛔)

- Exécution réelle des deux orchestrateurs (aucune n'a eu lieu); réglages des environnements, relecteurs, connexions
  de service, groupes de variables, fichiers sécurisés (doc 05 § 3 et § 4).
- Locataire Entra ID et abonnements Azure par palier : `configurer-entra` n'a tourné qu'en `--simulation`.
- Clé publique des signataires; clé d'attestation du Key Vault (Azure DevOps); hôtes et noms publics des paliers OVH.
