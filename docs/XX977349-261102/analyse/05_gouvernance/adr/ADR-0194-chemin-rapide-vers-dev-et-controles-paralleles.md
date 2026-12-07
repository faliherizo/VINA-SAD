# ADR-0194 — Chemin rapide vers le palier dev; contrôles, analyse et signature en parallèle, exigés pour preprod et prod

- **Statut** : Accepté — orchestrateur GitHub modifié et analysé (actionlint); Azure DevOps inchangé
- **Date** : 2026-12-07
- **Exigences** : Devis 13.11, 16.3, 16.4, 16.5 (chaîne de livraison sûre), 13.14 (environnements distincts)
- **Modifie** : ADR-0162 (livraison par paliers) — enchaînement des gabarits seulement; les règles de promotion,
  de déploiement et de retour arrière (`telesoin/deploiement/pipeline/`) sont inchangées
- **Documents** : `docs/deploiement/05-pipeline-par-paliers.md` § 2, `.github/workflows/livraison-par-paliers.yml`,
  `gabarit-images.yml`, `gabarit-analyse-et-signature.yml`

## Contexte et problème

Chaque poussée sur `develop` attendait, avant de toucher le palier dev, la qualité de la chaîne, la construction et
les essais (~15 min), la porte de sécurité (~30 min : Trivy, npm audit, Dependency-Check, ZAP), puis les images
construites, analysées et signées (~10 min) : environ 45 minutes, et toute la livraison retardée par le plus lent des
contrôles. Le palier dev — qui sert aussi de démonstration sur OVH tant qu'Azure n'est pas en place (ADR-0133) — ne
demande pourtant aucune preuve : sa porte de promotion n'exige d'attestation d'aucun palier inférieur.

## Options envisagées

1. **Garder l'enchaînement** : dev ne reçoit que ce qui a passé tous les contrôles. Sûr, mais lent; une porte de
   sécurité en échec (base de vulnérabilités indisponible, faux positif) bloque même la démonstration.
2. **Chemin rapide vers dev, contrôles en parallèle, exigés au-dessus** *(retenue)*.
3. **Workflows séparés** (un workflow d'analyse, un de livraison, reliés par `workflow_run`) : découplage plus fort,
   mais la preuve que *cette* version a passé les contrôles se lirait d'une autre exécution — un lien fragile, alors
   qu'une exécution unique les porte d'elle-même.

## Décision

- Les **images** se construisent et se poussent par empreinte dès les paramètres calculés (`gabarit-images.yml`) :
  c'est tout ce qu'il faut au palier dev.
- L'**analyse Trivy des images poussées, la signature cosign et les attestations** (nomenclature CycloneDX, provenance)
  passent dans un gabarit distinct, `gabarit-analyse-et-signature.yml`, qui tourne pendant le déploiement de dev.
- **Qualité, construction et essais, porte de sécurité, analyse et signature** tournent en parallèle, indépendamment de
  dev. Leur échec ne retire pas dev; il **bloque preprod**, qui les exige tous réussis (et prod, qui suit preprod).
- La promotion d'un manifeste existant (rien à construire) reste inchangée : les contrôles ont été exigés à sa
  livraison d'origine, et la porte de promotion exige l'attestation du palier inférieur.

## Conséquences

- Dev reçoit une version en ~15 minutes (images puis déploiement) au lieu de ~45.
- Dev peut porter une version qu'un contrôle refusera ensuite. Il porte des données de démonstration seulement; une
  version refusée ne monte jamais en preprod ni en prod. L'échec reste visible dans l'exécution.
- Les images de dev ne sont signées qu'à la fin de l'analyse, après leur déploiement : dev n'en vérifie aucune
  signature (inchangé), preprod et prod les vérifient par l'attestation du palier inférieur (inchangé).
- La démonstration OVH sert l'environnement `production` (bandeau « données non réelles » masqué) alors que le palier
  dev attend `developpement` : la variable `TELESOIN_ENVIRONNEMENT_SERVI` de l'environnement GitHub `dev` fixe ce que
  l'essai de fumée attend. Elle n'est admise qu'au palier dev; à preprod et prod, l'environnement servi reste la preuve
  de la cible.
- **Azure DevOps** (`azure-pipelines.yml`) garde l'enchaînement d'ADR-0162; le même découpage s'y fera quand le
  projet Azure DevOps du client sera en place.
