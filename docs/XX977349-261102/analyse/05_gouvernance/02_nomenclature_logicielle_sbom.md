# Nomenclature logicielle (SBOM) et inventaire des composantes

> Devis **13.11** (nomenclature logicielle ou preuve équivalente des composants critiques) et **16.3**
> (inventaire des composantes et dépendances). Décision : [ADR-0046](adr/ADR-0046-chaine-de-livraison-sbom-cyclonedx-et-gestion-des-vulnerabilites.md).
> Révision 2026-12-15 : remise avant l'adjudication, selon l'[addenda no 4](../questions/reponses_addenda_4.md) (§ 4).

## 1. Ce qui est inventorié

| Composante | Source de vérité | Outil de référence (CI, réseau) | Repli hors ligne (poste) |
|---|---|---|---|
| API (Spring Boot, 5 modules Maven) | `telesoin/telesoin-api/**/pom.xml`, résolution Maven | `cyclonedx-maven-plugin` 2.9.1, profil `sbom`, agrégé sur le réacteur | `mvn -o dependency:list` → `outils/sbom/nomenclature-hors-ligne.mjs` (SHA-256 lus dans `~/.m2`) |
| Interface web (Angular) | `telesoin/telesoin-ui/package-lock.json` | `@cyclonedx/cyclonedx-npm` (script `npm run sbom`) | verrou npm → générateur (SHA-512 de l'intégrité, licences) |
| Application mobile (Expo) | `telesoin/telesoin-mobile/package-lock.json` | `@cyclonedx/cyclonedx-npm` (script `npm run sbom`) | idem |
| Images de conteneurs (API, interface) | `telesoin/telesoin-api/Dockerfile`, `telesoin/telesoin-ui/Dockerfile` | Trivy (`--format cyclonedx`), tâche `images` de la CI | — (exige Docker et Trivy) |
| Composants tiers déployés à côté (PostgreSQL, LiveKit) | `telesoin/docker-compose.yml` (images épinglées) | Trivy sur l'image épinglée, à ajouter à la liste `TELESOIN_IMAGES` | — |

Portée retenue : les composants **livrés**. Les dépendances d'essai (Maven `test`, `provided`) et les
outils de développement npm (`dev`) n'entrent pas dans l'exécutable et n'apparaissent pas à
l'inventaire; ils restent analysés par `npm audit` et Dependabot.

Format : **CycloneDX 1.6, JSON** (et XML pour l'API). Chaque composant porte son identifiant de paquet
(`purl`), sa version, une empreinte et, quand la source la fournit, sa licence.

## 2. Produire les nomenclatures — une seule commande

```bash
cd telesoin
outils/produire-sbom.sh            # hors ligne : repli, depuis les verrous et le dépôt Maven local
outils/produire-sbom.sh --reseau   # référence : CycloneDX Maven + cyclonedx-npm (+ images si Trivy)
```

Résultat dans `telesoin/livrables/sbom/` (non versionné) : `telesoin-api.cdx.json`,
`telesoin-ui.cdx.json`, `telesoin-mobile.cdx.json` (+ `telesoin-api.cdx.xml` et `image-*.cdx.json` en
mode réseau) et `SHA256SUMS`. La version inscrite est `git describe`; la CI fixe `SOURCE_DATE_EPOCH` à la
date du commit pour que l'horodatage soit reproductible.

Commandes unitaires, avec réseau :

```bash
cd telesoin/telesoin-api && mvn -B -P sbom -DskipTests package       # target/telesoin-api.cdx.{json,xml}
cd telesoin/telesoin-ui && npm run sbom                                # telesoin-ui.cdx.json
cd telesoin/telesoin-mobile && npm run sbom                            # telesoin-mobile.cdx.json
trivy image --format cyclonedx --output image-api.cdx.json telesoin-api:<version>
```

**Pourquoi un profil et un repli.** La construction de l'équipe est hors ligne (`mvn -o`) : le greffon
CycloneDX n'est pas dans le dépôt Maven local et `@cyclonedx/cyclonedx-npm` n'est pas installé. Les
déclarer dans la construction par défaut casserait `mvn -o verify`. Le profil `sbom` et le script npm
`sbom` ne s'exécutent que sur demande; à leur première exécution avec réseau, le greffon et l'outil
sont téléchargés une fois. `@cyclonedx/cyclonedx-npm` 7.0.1 (épinglé dans chaque `package.json`) lit
le seul verrou (`--package-lock-only`) : aucune installation de `node_modules` n'est nécessaire.

Mesures du 2026-11-20 (commit `b4791ee4` + ce lot) :

| Application | Référence (`--reseau`) | Repli hors ligne | Comparaison |
|---|---:|---:|---|
| API | 142 composants, graphe des dépendances, JSON + XML | 137 (tous avec SHA-256) | Mêmes dépendances tierces; la référence compte en plus les 5 modules du produit |
| Interface | 22 | 22 | Ensembles identiques |
| Mobile | 515 entrées imbriquées, 479 paquets distincts, graphe | 479 | Ensembles de paquets identiques (la référence imbrique les copies d'un même paquet) |

Le repli retrouve donc exactement les paquets tiers de la référence; il n'en donne ni le graphe ni
les licences Maven.

## 3. Livraison au client

| Moment | Ce qui est remis | Où |
|---|---|---|
| Chaque fusion sur `develop` et `main` | Nomenclatures de référence + images | Artefacts `sbom-<commit>` et `sbom-image-*` de la CI (conservés 400 jours) |
| Chaque version étiquetée (`v*`) | Les mêmes, jointes à la version et à la note de version | Version publiée; référencée par la note de version (lot TI 16, ADR-0038) |
| Sur demande de l'organisme | Nomenclatures de la version en production | Extraites de la version publiée; vérifiables par `SHA256SUMS` |

Les **composants critiques** au sens de 13.11 sont repérables dans la nomenclature sans liste tenue à
la main : cadriciel (Spring Boot, Angular, Expo/React Native), sécurité (Spring Security, Nimbus
JOSE+JWT pour l'OIDC), accès aux données (pilote PostgreSQL, Liquibase), temps réel (`livekit-client`, `@stomp/stompjs`), IA
(`com.anthropic:*`), et images de base (Temurin JRE, nginx non privilégié).

## 4. Remise à l'organisme avant l'adjudication (addenda no 4)

L'organisme n'exige **aucune SBOM au dépôt** (21 décembre 2026). Le plus bas soumissionnaire conforme la remet **avant
que le contrat puisse lui être adjugé**, aux personnes que l'organisme désigne au besoin. Une SBOM décrit la surface
d'attaque : elle ne figure ni dans la soumission, ni sur la vitrine, ni dans un courriel ordinaire.

| Pièce | Critère | Format | Source |
|---|---|---|---|
| API, application web, application mobile | 13.11, 16.3 | CycloneDX 1.6 (JSON; XML aussi pour l'API) | Artefact `sbom-<commit>` de la CI, avec `SHA256SUMS` |
| Images de conteneurs de l'API et de l'interface | 13.11, 16.3 | CycloneDX 1.6 | Artefact `securite-<commit>` : `image-api.cdx.json`, `image-ui.cdx.json` |
| Client de relevé des horaires, facultatif et installé chez l'organisme | 13.5 | CycloneDX 1.6 | Produite depuis l'image remise (commande ci-dessous) |

**Assembler l'ensemble** de la version démontrée (celle que l'organisme a vue, dont `.env.livraison` donne le commit) :

```bash
gh run download <exécution> -n sbom-<commit> -D remise-sbom
gh run download <exécution> -n securite-<commit> -D securite
cp securite/image-api.cdx.json securite/image-ui.cdx.json remise-sbom/
docker build -t telesoin-releve-des-horaires:1.0 telesoin/outils/releve-des-horaires
docker run --rm -v /var/run/docker.sock:/var/run/docker.sock aquasec/trivy:0.68.1 \
  image --quiet --format cyclonedx telesoin-releve-des-horaires:1.0 > remise-sbom/releve-des-horaires.cdx.json
cd remise-sbom && shasum -a 256 -c SHA256SUMS && shasum -a 256 *.json *.xml > SHA256SUMS
```

Répété le 2026-12-15 sur la version alors en démonstration (`29380507912d`, exécution 49644523614) : empreintes exactes;
API 211 composants, interface 68, mobile 586, image de l'API 281, image de l'interface 72, client de relevé 218 (tous
venus de son image de base : il n'a aucune dépendance tierce).

**Remettre** :

1. Demander à l'organisme, par écrit, le nom des destinataires et le canal protégé qu'il préfère; à défaut, proposer un
   dépôt chiffré à accès nominatif, limité dans le temps.
2. Marquer l'envoi « Confidentiel — renseignements de sécurité »; communiquer les empreintes par un autre canal.
3. Consigner la date, la version, les empreintes et les destinataires.
4. Joindre le rapport d'analyse des vulnérabilités de la même version s'il est demandé (artefact `securite-<commit>`).

Les artefacts de la CI sont conservés 400 jours, bien au-delà de la validité des soumissions (4 février 2027, 6 mars au plus
tard).

## 5. Essais

- Générateur de repli : `cd telesoin && node --test --experimental-test-coverage --test-coverage-include='outils/sbom/nomenclature-hors-ligne.mjs' --test-coverage-lines=96 --test-coverage-branches=92 'outils/sbom/*.test.mjs'`
  — 19 essais, 100 % des lignes, 98,6 % des branches; exécuté par la CI avant toute production.
- Construction hors ligne inchangée : les profils `sbom` et `vulnerabilites` ne sont jamais actifs par
  défaut (`mvn -o -q clean verify` vert).

## 6. Ce qui reste à faire

- Remettre l'ensemble du § 4 si notre soumission est la plus basse conforme.
- Joindre la nomenclature de référence à la première version étiquetée. La CI, elle, produit et conserve les
  nomenclatures de l'application et des images à chaque version livrée (constaté le 2026-12-15).
