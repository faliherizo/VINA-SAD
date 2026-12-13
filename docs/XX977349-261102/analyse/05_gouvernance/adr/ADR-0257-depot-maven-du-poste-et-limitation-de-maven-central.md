# ADR-0257 — Dépôt Maven du poste fourni à la porte de sécurité, face à la limitation de Maven Central

- **Statut** : Accepté
- **Date** : 2026-12-13
- **Story** : correctif de la CI (porte de sécurité de develop en échec trois fois le 2026-12-13, exécution
  49126703980)
- **S'appuie sur** : ADR-0046 (chaîne de livraison), ADR-0106 (porte de sécurité exécutée par `analyser.sh`), ADR-0162
  (orchestrateur `livraison-par-paliers.yml`)
- **Attente externe** : aucune

## Contexte et problème

Maven Central répond `429 Too Many Requests` aux exécuteurs partagés de GitHub Actions. Le `journal.txt` de la porte
de sécurité montrait deux échecs, sans défaut du code :

1. **Dependency-Check** : `org.owasp:dependency-check-maven:pom:12.2.2 (absent)`, 429. Le cache Maven restauré par la
   porte est préchauffé par le job « API — construction », qui ne résolvait pas le profil `vulnerabilites`; le greffon
   n'y était donc jamais. Les réessais de `.mvn/maven.config` (8, jusqu'à 2 min) ont tenu 13 minutes, sans succès.
2. **Image de l'API** : `docker build` lançait `dependency:go-offline` puis `package` sur un cache monté vide (rien du
   `~/.m2` de l'exécuteur n'entre dans BuildKit) et sans `maven.config` (`.mvn/` exclu par `.dockerignore`), donc
   sans réessai : environ 2 250 téléchargements par construction. Premier 429, image absente, et ZAP échouait faute
   d'image.

Changer `.mvn/version-du-cache-ci` avait réparé un cache corrompu, pas ce défaut.

## Options considérées

1. **Rendre les étapes tolérantes** (`continue-on-error`, Dependency-Check sauté sur 429) — écartée : une analyse
   non faite passerait pour une analyse réussie; la porte doit échouer quand un outil n'a pas tourné.
2. **Plus de réessais seulement** — insuffisante : ils étaient déjà là pour Dependency-Check, et Central a refusé
   13 minutes durant. Gardés, et étendus à l'image.
3. **Construire l'exécutable hors de Docker et le copier dans l'image** — écartée : la porte analyserait une image
   construite autrement que celle de production (`gabarit-images.yml`), et le `Dockerfile` cesserait de se suffire.
4. **Miroir Maven (Nexus, Artifactory) ou jeton Central** — écartée pour l'instant : un service de plus à exploiter
   pour un problème que le cache règle; à reconsidérer si les 429 touchent aussi les jobs à cache exact.
5. **Fournir à `docker build` le dépôt Maven du poste en lecture seule (retenue)**, et compléter le cache préchauffé.

## Décision

- **Préchauffage** : le job « API — construction » résout aussi les greffons du profil `vulnerabilites`
  (`dependency:resolve-plugins`, dépendances du greffon comprises). `version-du-cache-ci` passe à `2026-12-13-2` :
  un cache retrouvé n'est jamais resauvegardé.
- **Porte de sécurité** : le cache Maven est restauré par `actions/cache/restore`, clé exacte de `setup-java` d'abord,
  sinon le plus récent cache `setup-java-Linux-x64-maven-*`. La porte part en même temps que la construction : après
  un changement de pom, la clé exacte n'existe pas encore, et `setup-java` (clé exacte seulement) repartait de rien.
  La porte ne sauvegarde jamais ce cache.
- **Image de l'API** : le `Dockerfile` déclare une étape vide `FROM scratch AS depot-maven-du-poste`, montée en
  lecture seule et passée à Maven comme `maven.repo.local.tail` (Maven 3.9 : consulté avant le réseau, jamais écrit).
  `analyser.sh` la remplace par le dépôt du poste (`--build-context depot-maven-du-poste=…`) quand
  `DEPOT_MAVEN_IMAGES` est renseignée — par la CI seulement : sur un poste, `~/.m2` pèse plusieurs Go à transférer.
  À ce moment, Dependency-Check a déjà résolu tout le réacteur dans ce dépôt.
- `.mvn/maven.config` entre dans l'image (exception dans `.dockerignore`) : les réessais sur 429 et 5xx valent aussi
  dans `docker build`, y compris pour les images de livraison.
- L'étape `dependency:go-offline` est retirée : elle ne laissait rien dans la couche (les dépendances vont au cache
  monté) et demandait 2 250 artefacts contre 1 062 pour `package` seul (mesuré le 2026-12-13). Avec le dépôt du poste
  en queue, `package` n'en a téléchargé aucun.

## Conséquences

- Sans contexte fourni (poste, `gabarit-images.yml`), l'étape `depot-maven-du-poste` est vide : l'image se construit
  comme avant, depuis Maven Central, avec des réessais en plus et deux fois moins de requêtes.
- Le contenu de l'image ne dépend pas de la provenance des artefacts : versions fixées par les pom, octets identiques
  dans Central et dans le cache qui en vient. L'image de livraison n'utilise pas le cache de la CI : sa provenance
  SLSA reste celle d'une construction depuis Central.
- La première exécution après ce changement peut encore restaurer l'ancien cache (sans `dependency-check-maven`) si la
  porte démarre avant la sauvegarde du nouveau; les suivantes ont le greffon.
- Une vraie vulnérabilité, ou un outil qui ne tourne pas, fait toujours échouer la porte : rien n'est rendu facultatif.
