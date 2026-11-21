# Politique de gestion des vulnérabilités et des correctifs

> Devis **16.4** (processus documenté couvrant la SOLUTION, ses interfaces, dépendances, images et
> infrastructures) et **16.5** (correctifs critiques validés et déployés selon un délai fondé sur le
> risque, **sans dépasser trois semaines** sauf mesure compensatoire approuvée et documentée).
> Décision : [ADR-0046](adr/ADR-0046-chaine-de-livraison-sbom-cyclonedx-et-gestion-des-vulnerabilites.md).
> Registre : [04_registre_des_correctifs.md](04_registre_des_correctifs.md). Révision 2026-11-20.

## 1. Portée

| Surface | Exemples | Détection |
|---|---|---|
| Code de la solution | API Java, interface Angular, mobile Expo | Analyse statique, essais d'autorisation par point d'entrée, revue, essai d'intrusion annuel |
| Dépendances | Maven (API), npm (interface, mobile) | OWASP Dependency-Check, `npm audit`, Dependabot |
| Images de conteneurs | `telesoin-api`, `telesoin-ui`, PostgreSQL, LiveKit | Trivy (vulnérabilités et nomenclature), Dependabot `docker` |
| Interfaces | OIDC des établissements, temps réel, moteur d'IA, interfaces HL7/SFTP (lot TI 5) | Veille des fournisseurs, DAST en acceptation |
| Infrastructure | Hôtes, Kubernetes ou service géré, base gérée, réseau, coffre | Bulletins de l'hébergeur canadien, analyse de configuration (IaC) |
| Chaîne de livraison | Actions GitHub, greffons Maven | Dependabot `github-actions`, versions épinglées |

## 2. Sources de veille

| Source | Couvre | Fréquence |
|---|---|---|
| Base NVD (via Dependency-Check, clé d'API dans le coffre de la CI) | CVE des dépendances Java | Chaque construction + chaque lundi |
| GitHub Advisory Database (Dependabot, `npm audit`) | Dépendances Maven et npm, actions | Continue (alertes) + hebdomadaire |
| Base de Trivy (avis des distributions Alpine, Debian; GHSA) | Paquets système des images | Chaque construction + chaque lundi |
| Avis du Centre canadien pour la cybersécurité (CCCS) | Vulnérabilités activement exploitées au Canada | Abonnement, lecture quotidienne |
| Catalogue CISA KEV | Exploitation active connue (relève la priorité) | Croisé à chaque triage |
| Bulletins des éditeurs (Spring, Angular, Expo, PostgreSQL, LiveKit, nginx, Temurin) | Avis avant affectation de CVE | Abonnement |
| Avis transmis par l'organisme ou un établissement | Toute surface | À réception, triage dans le jour ouvrable |

## 3. Outillage en service

| Outil | Configuration | Seuil bloquant |
|---|---|---|
| Dependabot | `.github/dependabot.yml` : Maven, npm ×2, Docker ×2, actions; hebdomadaire, alertes immédiates | — (ouvre des demandes de fusion) |
| OWASP Dependency-Check 12.1.3 | Profil Maven `vulnerabilites`, exemptions `telesoin-api/dependency-check-exemptions.xml` | CVSS ≥ 7 |
| `npm audit` | Script `npm run audit:vulnerabilites` (interface, mobile) | `high` et plus, dépendances livrées |
| Trivy | Tâche `images` de la CI | CRITICAL, HIGH corrigeables |
| Nomenclature CycloneDX | `outils/produire-sbom.sh` (voir [02](02_nomenclature_logicielle_sbom.md)) | — (permet de répondre en minutes à « sommes-nous touchés? ») |
| CI | `.github/workflows/securite-chaine-de-livraison.yml` : PR, fusion, étiquette, chaque lundi | Tâche rouge = fusion refusée |

Hors ligne (poste de l'équipe, base NVD déjà présente dans `~/.m2`) :
`mvn -B -nsu -P vulnerabilites -DskipTests -Ddependency-check.autoUpdate=false verify` — le greffon
refuse le mode `-o` (« requires online mode »), mais n'utilise pas le réseau quand la mise à jour est
désactivée.

## 4. Classement par risque

Le classement part du score **CVSS de base**, puis est **ajusté au contexte** de la solution par la
personne responsable du triage, qui consigne son raisonnement au registre.

| Classe | Point de départ | Relèvement | Abaissement |
|---|---|---|---|
| **Critique** | CVSS ≥ 9,0 | Exploitation active (KEV, CCCS); composant exposé à Internet; accès possible à des renseignements de santé ou contournement d'authentification | Code vulnérable non atteignable (démontré), composant absent de l'exécutable |
| **Élevée** | 7,0 – 8,9 | idem | idem |
| **Moyenne** | 4,0 – 6,9 | idem | idem |
| **Faible** | < 4,0 | — | — |

Un abaissement n'est jamais tacite : il est une **décision consignée** (registre, avec preuve).

## 5. Délais de correction

Délais comptés **de la publication de l'avis** (ou de sa réception, si elle est plus tardive) au
**déploiement en production**.

| Classe | Triage | Correctif en production | Plafond contractuel |
|---|---|---|---|
| Critique | ≤ 24 h | **≤ 72 h** (objectif de l'architecture, 05 § 5.3) | **3 semaines (21 jours)**, Devis 16.5 |
| Élevée | ≤ 2 jours ouvrables | ≤ 14 jours | 21 jours |
| Moyenne | ≤ 5 jours ouvrables | Prochaine version planifiée, ≤ 90 jours | — |
| Faible | Revue mensuelle | Mise à jour courante des dépendances | — |

Le chemin d'un correctif critique ou élevé est le **chemin accéléré** du processus de changement
([05](05_processus_de_changement.md), § 4) : mêmes portes automatisées, validation en Test/Formation
réduite au périmètre touché, approbation du responsable de la sécurité, note de version publiée avant
le déploiement.

## 6. Mesure compensatoire (dépassement du délai)

Lorsqu'un correctif ne peut pas être déployé dans le délai (aucun correctif publié, incompatibilité,
risque de régression majeur), une **mesure compensatoire** est mise en place **avant l'échéance** :

1. Nature : retrait ou désactivation de la fonction touchée (module désactivable par établissement,
   ADR-0005), règle WAF, restriction réseau, configuration durcie, surveillance renforcée.
2. Approbation : **responsable de la sécurité du SOUMISSIONNAIRE et représentant désigné de
   l'organisme** (à confirmer : Q-16.5, ci-dessous); l'approbation est consignée au registre.
3. Échéance : la mesure est datée; elle est revue au plus tard tous les 21 jours tant que le correctif
   n'est pas déployé.
4. Trace dans l'outillage : une exemption Dependency-Check (`dependency-check-exemptions.xml`, attribut
   `until`) ou un `.trivyignore` commenté porte **la référence de l'entrée au registre**; une exemption
   échue fait de nouveau échouer la construction.

## 7. Registre et rapports

Chaque vulnérabilité retenue au triage reçoit une entrée au [registre des correctifs](04_registre_des_correctifs.md) :
identifiant, source, composant et version, classe et justification, dates (avis, triage, correctif,
validation Test/Formation, production), version livrée, délai obtenu, mesure compensatoire éventuelle.

Rapport remis à l'organisme : **mensuel** (synthèse du registre : ouvertes, fermées, délais, dépassements)
et **à chaque critique** (dans les 24 h du triage, puis à la fermeture). Un exemple de rapport figure au
registre.

## 8. Rôles

| Rôle | Responsabilité |
|---|---|
| Responsable de la sécurité (SOUMISSIONNAIRE) | Triage des critiques et élevées, approbation des mesures compensatoires, rapport |
| Équipe de développement | Correctif, essais, nomenclature à jour |
| Exploitation | Validation en Test/Formation, déploiement, retour arrière |
| Organisme (représentant désigné) | Reçoit les rapports; co-approuve les mesures compensatoires (à confirmer) |

## 9. À confirmer avec l'organisme

- **Q-16.5** : qui, chez l'organisme, approuve une mesure compensatoire, et par quel canal?
- Fenêtres de déploiement admises pour un correctif critique hors de la fenêtre de maintenance, et
  exemption des préavis de 14.8 et 17.1 pour un correctif de sécurité urgent (déjà posée : **QR-32**).
- Format attendu du rapport mensuel (le registre en Markdown, ou un gabarit de l'organisme).
