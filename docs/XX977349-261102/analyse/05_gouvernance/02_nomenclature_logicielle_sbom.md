# Nomenclature logicielle (SBOM) et inventaire des composantes

> Devis **13.11** (nomenclature logicielle ou preuve équivalente des composants critiques) et **16.3**
> (inventaire des composantes et dépendances). Décision : [ADR-0046](adr/ADR-0046-chaine-de-livraison-sbom-cyclonedx-et-gestion-des-vulnerabilites.md).
> Révision 2026-11-20.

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

## 4. Essais

- Générateur de repli : `cd telesoin && node --test --experimental-test-coverage --test-coverage-include='outils/sbom/nomenclature-hors-ligne.mjs' --test-coverage-lines=96 --test-coverage-branches=92 'outils/sbom/*.test.mjs'`
  — 19 essais, 100 % des lignes, 98,6 % des branches; exécuté par la CI avant toute production.
- Construction hors ligne inchangée : les profils `sbom` et `vulnerabilites` ne sont jamais actifs par
  défaut (`mvn -o -q clean verify` vert).

## 5. Ce qui reste à faire

- Le mode `--reseau` a tourné sur le poste le 2026-11-20 (API, interface, mobile); reste la **CI**
  (activer GitHub Actions sur le dépôt distant), les **images** (Trivy n'est pas installé sur le
  poste) et la première nomenclature de référence jointe à une version étiquetée.
- Signature des images et attestation de la nomenclature (cosign) : prévue au § 9.3 de l'architecture
  (« images signées, SBOM joint »), non outillée par ce lot.
