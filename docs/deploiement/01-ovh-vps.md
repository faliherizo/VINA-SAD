# Déploiement sur un VPS OVH Cloud (Ubuntu)

*Chapitre d'exploitation. Public : personne chargée de mettre la plateforme en ligne pour une
démonstration, un pilote ou un environnement d'essai.*

| | |
|---|---|
| **Version** | 2.1 — coffre de clés et entrepôt des documents auto-hébergés (ADR-0161) |
| **Date** | 2026-11-27 |
| **Projet** | VINA TÉLÉSOIN — télésurveillance et soins virtuels à domicile |
| **Pile** | Angular 21 · Spring Boot 3.5.16 / Java 21 · PostgreSQL 16 · LiveKit 1.9 · Docker |
| **Cible** | OVH Cloud VPS — Ubuntu 24.04 — **région Beauharnois (BHS)** |
| **Sous-domaine de référence** | `telesoin.vinaitsolution.com` |
| **Documents liés** | [Architecture de solution](../architecture-solution.md) · [Sécurité et renseignements](../reponse-avis/06-securite-renseignements.md) · [Décisions d'architecture](../dossier-de-sante/03-adr.md) · [Chaîne de livraison par paliers](05-pipeline-par-paliers.md) |

---

## Table des matières

- [1. Ce que ce document est — et ce qu'il n'est pas](#1-ce-que-ce-document-est--et-ce-quil-nest-pas)
  - [1.1 Résidence des données — Beauharnois, pas Gravelines](#11-résidence-des-données--beauharnois-pas-gravelines)
  - [1.2 Ce qui diffère du déploiement CMS](#12-ce-qui-diffère-du-déploiement-cms)
  - [1.3 Aide à l'interprétation — le réglage qui fait sortir des données](#13-aide-à-linterprétation--le-réglage-qui-fait-sortir-des-données)
- [2. Ce que la plateforme demande](#2-ce-que-la-plateforme-demande)
  - [2.1 Budget mémoire — mesuré, pas estimé](#21-budget-mémoire--mesuré-pas-estimé)
  - [2.2 Le piège du tas de la machine virtuelle Java](#22-le-piège-du-tas-de-la-machine-virtuelle-java)
  - [2.3 Taille des images](#23-taille-des-images)
- [3. Choix de l'offre OVH](#3-choix-de-loffre-ovh)
- [4. Réseau — ports, pare-feu, noms](#4-réseau--ports-pare-feu-noms)
  - [4.1 Le piège : les ports du média](#41-le-piège--les-ports-du-média)
  - [4.2 Règles du pare-feu OVH Edge Network](#42-règles-du-pare-feu-ovh-edge-network)
  - [4.3 Enregistrements DNS](#43-enregistrements-dns)
  - [4.4 Le piège de `TELESOIN_MEDIA_IP`](#44-le-piège-de-telesoin_media_ip)
- [5. Préparation du serveur](#5-préparation-du-serveur)
- [6. Porter le code et construire les images](#6-porter-le-code-et-construire-les-images)
  - [6.1 Voie A — transférer les sources et construire sur le VPS](#61-voie-a--transférer-les-sources-et-construire-sur-le-vps)
  - [6.2 Voie B — construire ailleurs et transférer les images](#62-voie-b--construire-ailleurs-et-transférer-les-images)
- [7. Fichier `.env`](#7-fichier-env)
  - [7.1 Deux comptes de base de données — et la conversion d'une base existante](#71-deux-comptes-de-base-de-données--et-la-conversion-dune-base-existante)
  - [7.2 Coffre de clés et entrepôt des documents — initialisation unique d'OpenBao](#72-coffre-de-clés-et-entrepôt-des-documents--initialisation-unique-dopenbao)
- [8. Le fichier de composition](#8-le-fichier-de-composition)
- [9. Démarrage](#9-démarrage)
  - [9.1 Vérifier ce qui n'est **pas** exposé](#91-vérifier-ce-qui-nest-pas-exposé)
  - [9.2 Ce que les conteneurs ne peuvent pas faire](#92-ce-que-les-conteneurs-ne-peuvent-pas-faire)
  - [9.3 Journaux](#93-journaux)
- [10. Nginx — relais central](#10-nginx--relais-central)
  - [10.0 Où vit la configuration](#100-où-vit-la-configuration)
  - [10.1 Joindre les deux piles — **avant** de recharger nginx](#101-joindre-les-deux-piles--avant-de-recharger-nginx)
  - [10.2 Rendre la liaison durable](#102-rendre-la-liaison-durable)
  - [10.3 Ne pas laisser un projet arrêté empêcher nginx de démarrer](#103-ne-pas-laisser-un-projet-arrêté-empêcher-nginx-de-démarrer)
  - [10.4 Bloc de service](#104-bloc-de-service)
  - [10.5 Le bloc HTTP `:80` — à étendre, non à dupliquer](#105-le-bloc-http-80--à-étendre-non-à-dupliquer)
  - [10.6 Appliquer](#106-appliquer)
- [11. Certificats SSL](#11-certificats-ssl)
- [12. Co-hébergement avec les applications déjà en place](#12-co-hébergement-avec-les-applications-déjà-en-place)
  - [12.1 Conflits de ports — le cas réel de ce serveur](#121-conflits-de-ports--le-cas-réel-de-ce-serveur)
  - [12.2 Budget mémoire du serveur mutualisé](#122-budget-mémoire-du-serveur-mutualisé)
- [13. Vérification — celles qui comptent vraiment](#13-vérification--celles-qui-comptent-vraiment)
  - [13.1 Le contrôle qui vaut tous les autres](#131-le-contrôle-qui-vaut-tous-les-autres)
  - [13.2 La suite complète contre la pile déployée](#132-la-suite-complète-contre-la-pile-déployée)
- [14. Sauvegardes](#14-sauvegardes)
  - [14.1 Restauration](#141-restauration)
  - [14.2 Volumes `cles` et `documents`](#142-volumes-cles-et-documents)
- [15. Mise à jour et retour arrière](#15-mise-à-jour-et-retour-arrière)
  - [15.0 Par la chaîne de livraison (ADR-0162)](#150-par-la-chaîne-de-livraison-adr-0162)
  - [15.1 Répéter le déploiement avant de le faire](#151-répéter-le-déploiement-avant-de-le-faire)
  - [15.2 Passage au coffre et à l'entrepôt auto-hébergés (incident du 2026-11-27)](#152-passage-au-coffre-et-à-lentrepôt-auto-hébergés-incident-du-2026-11-27)
- [16. Supervision](#16-supervision)
- [17. Ce que la donnée de santé impose en plus](#17-ce-que-la-donnée-de-santé-impose-en-plus)
- [18. Ce que ce déploiement ne fournit pas](#18-ce-que-ce-déploiement-ne-fournit-pas)
- [19. Aide-mémoire des pannes propres à ce produit](#19-aide-mémoire-des-pannes-propres-à-ce-produit)
- [20. Liste de contrôle](#20-liste-de-contrôle)

---

## 1. Ce que ce document est — et ce qu'il n'est pas

**Ce document décrit la mise en ligne de la plateforme sur un seul serveur OVH**, en conteneurs, pour
une démonstration, un pilote ou un environnement d'essai partagé.

**Ce n'est pas l'hébergement proposé à l'Établissement.** Celui-ci est décrit au [document 6 de la
réponse](../reponse-avis/06-securite-renseignements.md) : logiciel-service infonuagique sur OVHcloud
Beauharnois, environnements de production, de formation et hors production **strictement séparés**,
avec les engagements de l'[architecture de solution](../architecture-solution.md) — disponibilité de
99,5 % en heures de suivi clinique, reprise en moins de quatre heures, perte de données limitée à
quinze minutes sur les mesures et les alertes.

Un VPS unique ne tient aucun de ces trois engagements. La section [18](#18-ce-que-ce-déploiement-ne-fournit-pas)
les énumère un par un, pour qu'ils soient **assumés et non découverts**.

### 1.1 Résidence des données — Beauharnois, pas Gravelines

OVH propose des localisations européennes (Gravelines, Strasbourg) **et canadiennes (Beauharnois,
BHS — au Québec)**.

> 🚨 **Choisir BHS, sans exception.** Le document 6 de la réponse engage la solution sur une
> **région infonuagique située au Québec, sauvegardes comprises**. Un serveur français hébergerait
> des renseignements de santé de personnes québécoises hors du territoire : ce n'est pas un détail
> d'exploitation, c'est une décision de responsable de l'accès à l'information — et elle
> contredirait un engagement écrit.
>
> Le surcoût de BHS est nul ou marginal. Il n'y a aucune raison de s'en dispenser, **même pour une
> démonstration** : une démonstration finit toujours par recevoir de vraies données d'essai, et
> parfois de vrais dossiers.

### 1.2 Ce qui diffère du déploiement CMS

Ce guide reprend du [guide de déploiement du CMS](../../../vina%20solution/docs/DEPLOYMENT-OVH-VPS.md)
la préparation du serveur — commande du VPS, DNS, utilisateur `deploy`, Fail2Ban, Docker, swap. **On
ne la répète pas ici** : elle est identique et n'a pas à diverger en deux exemplaires.

Ce qui suit est **propre à VINA TÉLÉSOIN**.

| Point | CMS Headless | VINA TÉLÉSOIN |
|---|---|---|
| Ports à ouvrir | 80, 443 | 80, 443 **+ 7981/TCP + 30300/UDP** |
| Base de données | PostgreSQL 17 | PostgreSQL **16** |
| Exécution Java | Java 25 / Spring Boot 4 | Java **21** / Spring Boot **3.5.16** |
| Courtier de messages | RabbitMQ | *aucun* |
| Composant spécifique | — | **LiveKit** (appel audio et vidéo) |
| Donnée traitée | contenu éditorial | **renseignements de santé** — voir §17 |

Une différence casse le produit si elle est ignorée : **le serveur média exige des ports que le
guide du CMS n'ouvre pas** (§4.1).

### 1.3 Aide à l'interprétation — le réglage qui fait sortir des données

La plateforme accepte une clef `ANTHROPIC_API_KEY`. **Absente, le rédacteur local s'applique :
aucun renseignement de santé ne quitte le parc informatique.** Renseignée, les lectures sont
rédigées par un modèle distant.

Ce n'est pas un réglage de confort. Il déplace la frontière des données, et il suppose une
**évaluation des facteurs relatifs à la vie privée** avant d'être activé. Le laisser vide est le
réglage par défaut, et le bon (§17).

Il en va de même pour l'assistant conversationnel (`telesoin.assistant.moteur`) : le moteur local
est le défaut, et le passage à un moteur distant est une décision d'établissement qui ne suffit
d'ailleurs pas — chaque personne doit en outre y consentir, et son refus s'oppose à la
configuration.

---

## 2. Ce que la plateforme demande

Quatre services. Aucun outil n'est requis sur l'hôte au-delà de Docker.

| Service | Image | Rôle | Exposé publiquement ? |
|---|---|---|---|
| `ui` | construite (`telesoin-ui/Dockerfile`) | Interface Angular servie par nginx non privilégié ; relaie `/api` | Oui, via le nginx central |
| `api` | construite (`telesoin-api/Dockerfile`) | Serveur Spring Boot, JSON:API, migrations Liquibase | **Non** — jamais publié |
| `base` | `postgres:16-alpine` | Base de données | **Jamais** |
| `media` | `livekit/livekit-server:v1.9` | Appels audio et vidéo | Oui — **directement**, hors du relais (§4.1) |

### 2.1 Budget mémoire — mesuré, pas estimé

Relevé sur la pile complète (`docker stats`), **au repos, juste après démarrage** :

| Conteneur | Mémoire | Remarque |
|---|---:|---|
| `api` (Spring Boot / JVM) | **545 Mio** | Poste dominant, et de loin — voir §2.2 |
| `media` (LiveKit) | **81 Mio** | Au repos ; monte avec le nombre d'appels simultanés |
| `base` (PostgreSQL) | **30 Mio** | Jeu de démonstration chargé |
| `ui` (nginx + fichiers statiques) | **12 Mio** | Ne fait que servir des fichiers |
| **Total plateforme** | **≈ 670 Mio** | |

> 🔎 **Ce chiffre est un plancher, pas une prévision.** Il est relevé sans appel en cours, sans
> charge, et sur une base de démonstration. Le média croît avec les appels simultanés ; la JVM,
> elle, croît avec ce qu'on lui laisse prendre — c'est l'objet de la section suivante.

### 2.2 Le piège du tas de la machine virtuelle Java

L'image de l'API fixe `-XX:MaxRAMPercentage=75`. C'est le bon réglage — **à condition que le
conteneur ait une limite**. Sans limite, la JVM lit la mémoire de l'**hôte** et dimensionne son tas
en conséquence :

```bash
docker inspect telesoin-api-1 --format '{{.HostConfig.Memory}}'
# → 0  ← aucune limite

docker exec telesoin-api-1 sh -c \
  'java -XX:+PrintFlagsFinal -version 2>/dev/null | grep MaxHeapSize'
# → MaxHeapSize = 6165626880   ← 6,2 Go de tas maximal, sur une machine de 8 Go
```

Sur un serveur mutualisé de 16 Gio, la même règle autorise **12 Gio de tas**. L'API ne les prend pas
au repos — elle en consomme 545 Mio —, mais sous charge elle **grandit au lieu de collecter**,
parce que rien ne l'y oblige. Les autres piles du serveur cèdent alors la place, et la panne se
manifeste chez le voisin.

> ✅ **Poser une limite explicite** sur les services de la pile. Elle ne bride rien : elle dit à la
> JVM quelle est sa part.

```yaml
  api:
    mem_limit: 1500m        # tas maximal ≈ 1,1 Gio — trois fois le repos mesuré
  media:
    mem_limit: 512m
  base:
    mem_limit: 512m
  ui:
    mem_limit: 128m
```

### 2.3 Taille des images

| Image | Taille |
|---|---:|
| `telesoin-api` | **334 Mo** |
| `telesoin-ui` | **85 Mo** |
| `postgres:16-alpine` | 294 Mo |
| `livekit/livekit-server:v1.9` | 77 Mo |

Les deux images construites le sont **en deux étapes** : l'image finale de l'API ne contient ni
Maven, ni sources, ni cache de compilation — seulement un JRE et l'exécutable. Celle de l'interface
ne contient ni Node, ni `node_modules` — seulement nginx et des fichiers statiques.

---

## 3. Choix de l'offre OVH

| Offre | vCPU | RAM | Verdict |
|---|---|---|---|
| VPS Starter | 1 | 2 Go | ❌ La JVM et PostgreSQL s'y disputent tout, et un appel vidéo achève la machine |
| VPS Essential | 2 | 4 Go | ⚠️ Suffit à la plateforme seule, sans marge. Limites mémoire (§2.2) **obligatoires** |
| **VPS Comfort** ⭐ | 4 | 8 Go | ✅ **Recommandé pour la plateforme seule**, avec de la marge pour les appels |
| VPS Elite | 8 | 16 Go | ✅ Confortable en co-hébergement (§12) |

**Options à cocher à la commande** : sauvegarde automatique et instantané. Ajouter votre clef SSH
publique dès la commande. **Localisation : Beauharnois (BHS)** (§1.1).

> ⏳ **Où construire ?** Les deux voies sont décrites au §6. La construction sur le VPS est plus
> simple ; celle sur le poste de développement épargne au serveur la compilation Angular et Maven,
> qui sont les deux moments les plus gourmands de tout le déploiement.

---

## 4. Réseau — ports, pare-feu, noms

### 4.1 Le piège : les ports du média

Le guide du CMS conclut, à juste titre pour lui : *« ne pas ouvrir d'autres ports — ces services
communiquent uniquement via le réseau Docker interne »*. Appliqué tel quel à VINA TÉLÉSOIN, **tous
les appels vidéo échouent**, et ils échouent d'une façon particulièrement coûteuse à diagnostiquer :
l'écran affiche « Appel en cours », la signalisation ayant abouti par le port 443 — mais aucune
image ni aucun son ne circule, parce que **le média voyage directement entre les navigateurs**, hors
du relais HTTPS.

| Port | Protocole | Rôle | Conséquence s'il est fermé |
|---|---|---|---|
| 443 | TCP | Signalisation LiveKit (WebSocket), relayée par nginx | Aucun appel ne s'ouvre |
| **30300** | **UDP** | Flux média multiplexé (RTP/RTCP) | « Appel en cours » sans image ni son |
| **7981** | **TCP** | Repli TURN/TCP | Échec chez les usagers dont le pare-feu bloque l'UDP |

> ⚠️ **Le repli TCP n'est pas un luxe.** Beaucoup d'établissements et de résidences bloquent l'UDP
> sortant. Sans le 7981, l'appel fonctionne au bureau et échoue chez la personne suivie — le cas le
> plus difficile à reproduire, parce qu'il ne se manifeste jamais du côté de qui teste.

> **Relais TURN sur 443/TLS (ADR-0048).** Un poste dont le pare-feu n'ouvre que le 443 sortant ne
> joint ni le 30300 ni le 7981. Le relais `docker-compose.relais.yml` (coturn, TLS seul) lui ouvre
> une voie par le 443 : renseigner `TELESOIN_RELAIS_*` dans `.env` (voir `.env.exemple`), rendre le
> relais joignable sur le 443 public — adresse IP dédiée, ou aiguillage SNI du 443 de l'hôte vers
> 5349 en passage TLS — puis
> `docker compose -f docker-compose.yml -f docker-compose.relais.yml up -d`. Les ports 30300 et 7981
> restent utiles (latence) mais ne sont plus exigés des postes. Fiche réseau complète :
> `docs/XX977349-261102/analyse/02_architecture/11_fiche_reseau_et_securite_des_postes.md`.

### 4.2 Règles du pare-feu OVH Edge Network

> ⚠️ **UFW ne fonctionne pas sur un VPS OVH Cloud.** Le filtrage se configure dans l'espace client
> OVH (*Bare Metal Cloud → Network → IP → Configurer le Firewall Edge Network*). Créer **toutes** les
> règles **avant** d'activer le pare-feu : dès l'activation, tout ce qui n'est pas autorisé est
> bloqué, SSH compris.

| Priorité | Action | Protocole | Port | Rôle |
|---|---|---|---|---|
| 0 | Autoriser | TCP | 22 | SSH — **toujours en priorité 0** |
| 1 | Autoriser | TCP | 80 | HTTP (défi ACME, redirection) |
| 2 | Autoriser | TCP | 443 | HTTPS + signalisation média |
| 3 | Autoriser | **UDP** | **30300** | **Flux média** |
| 4 | Autoriser | TCP | **7981** | **Repli média TCP** |
| 19 | Refuser | TCP | tous | Bloquer le reste |

> 🚨 **Ne pas ouvrir** 5432 (PostgreSQL) ni 8080 (API) : ils ne sont publiés sur aucune interface.
> Vérifiable — `docker compose ps` ne doit montrer **aucun** mappage pour `base` et `api` (§9.1).

### 4.3 Enregistrements DNS

| Type | Sous-domaine de `vinaitsolution.com` | Cible |
|---|---|---|
| A | `telesoin` | `51.222.86.37` |
| CAA | `@` | `0 issue "letsencrypt.org"` *(déjà en place si d'autres applications sont servies)* |

```bash
dig telesoin.vinaitsolution.com A +short      # → 51.222.86.37
```

### 4.4 Le piège de `TELESOIN_MEDIA_IP`

C'est la deuxième cause d'échec des appels, et la moins évidente. LiveKit annonce aux navigateurs
l'adresse à laquelle le joindre — sa **candidature ICE**. La valeur par défaut, `127.0.0.1`,
convient au développement local et **casse tout appel** en production : chaque navigateur tente de
joindre *sa propre machine*.

```bash
# L'IP publique du VPS, vue de l'extérieur
curl -s https://ipinfo.io/ip

# Ce que LiveKit annonce réellement, une fois démarré
docker compose logs media | grep -i "node-ip\|candidate" | head -5
```

> Symptôme : l'appel s'établit des deux côtés, aucune piste vidéo n'arrive, et les journaux du
> navigateur montrent des candidats ICE en `127.0.0.1`.

---

## 5. Préparation du serveur

Identique au guide du CMS (§1.2). Une seule addition :

```bash
ssh deploy@51.222.86.37
mkdir -p ~/telesoin/{sauvegardes,journaux}
```

> 🔎 **Le nom du répertoire n'a pas d'importance ; celui du projet Compose en a.** Le
> `docker-compose.yml` déclare `name: telesoin` : les conteneurs s'appellent donc `telesoin-ui-1`,
> `telesoin-api-1`, `telesoin-media-1` et `telesoin-base-1` **où que le code soit posé**. C'est ce
> qui rend stables les noms d'amont du bloc nginx (§10).

---

## 6. Porter le code et construire les images

Deux voies. La première est plus simple, la seconde épargne au serveur toute compilation et rend le
retour arrière possible.

### 6.1 Voie A — transférer les sources et construire sur le VPS

Les artefacts de construction ne partent **pas** : ils pèsent dix fois les sources et seraient de
toute façon reconstruits dans l'image.

```bash
# Depuis la machine de développement, à la racine du projet
rsync -az --delete \
      --exclude node_modules --exclude target --exclude dist \
      --exclude .angular --exclude dist-web --exclude .env \
      telesoin/ deploy@telesoin.vinaitsolution.com:~/telesoin/
```

Environ **7 Mo**. Les vidéos de démonstration de la vitrine ne sont pas dans le dépôt (ADR-0147) : produites par
`npm run videos:exigences` puis `npm run videos:assembler` dans `telesoin-ui/src/assets/videos-des-exigences/`, elles
partent avec les sources si elles y sont au moment du transfert, et l'image les sert; sinon la vitrine annonce
qu'aucune vidéo n'est disponible.

> 🚨 **Transférer les sources AVANT le premier `docker compose up`.** La pile monte
> `./media/livekit.yaml` dans le conteneur média. Si ce fichier n'est pas encore là, **Docker crée
> un répertoire à sa place**, sans un mot — c'est son comportement pour toute source de montage
> absente. Le serveur média entre alors dans une boucle de redémarrage :
>
> ```
> read /etc/livekit.yaml: is a directory
> ```
>
> Il sort avec le **code 0**, donc `restart: unless-stopped` le relance indéfiniment, et
> `docker ps` affiche `Restarting (0)`. N'étant jamais en marche, il n'entre dans aucun réseau : le
> nginx central ne le résout pas, et refuse de recharger sur `host not found in upstream` — un
> message qui désigne le relais alors que la cause est un fichier absent trois couches plus bas.
>
> **Le répertoire ne disparaît pas tout seul, et `scp` ne le corrige pas** — il écrirait *dedans*.
> Il faut l'ôter d'abord :
>
> ```bash
> # Sur le VPS
> docker compose stop media               # arrêter la boucle
> ls -ld ~/telesoin/media/livekit.yaml    # « drwx… » confirme le répertoire
> rmdir ~/telesoin/media/livekit.yaml
>
> # Depuis le poste de développement
> scp telesoin/media/livekit.yaml deploy@51.222.86.37:~/telesoin/media/livekit.yaml
>
> # Sur le VPS
> ls -l ~/telesoin/media/livekit.yaml     # « -rw… », ~2,5 Kio
> docker compose up -d media
> docker logs telesoin-media-1 --tail 20  # doit annoncer son démarrage, non « is a directory »
> ```

> 🚨 **`--exclude .env` n'est pas une précaution de style.** Le fichier de développement porte des
> secrets de développement ; le pousser en production les y installerait, et personne ne s'en
> apercevrait — la pile démarrerait normalement. Le fichier de production s'écrit **sur le serveur**
> (§7).

```bash
cd ~/telesoin
docker compose build      # 8 à 15 min à froid ; les couches suivantes sont mises en cache
```

> ⚠️ **Prévoir le swap.** La compilation Angular et celle de Maven sont les deux moments les plus
> gourmands de tout le déploiement, et un VPS d'entrée de gamme s'y arrête net — le conteneur de
> construction est tué par le noyau et Docker rapporte un **code de sortie 137**, sans autre
> explication. Le swap configuré au §3 du guide CMS suffit ; sans lui, la construction échoue à un
> endroit qui ne désigne pas la cause.

### 6.2 Voie B — construire ailleurs et transférer les images

Les images sont indépendantes de la machine. C'est aussi ce qui rend une mise à jour réversible :
l'image précédente reste disponible sous son nom.

```bash
# Sur la machine de développement
cd telesoin
export ETIQUETTE=$(date +%Y%m%d-%H%M%S)
docker compose build
docker tag telesoin-api telesoin-api:$ETIQUETTE
docker tag telesoin-ui  telesoin-ui:$ETIQUETTE

docker save telesoin-api:latest telesoin-api:$ETIQUETTE | gzip > /tmp/telesoin-api.tar.gz
docker save telesoin-ui:latest  telesoin-ui:$ETIQUETTE  | gzip > /tmp/telesoin-ui.tar.gz
scp /tmp/telesoin-*.tar.gz deploy@51.222.86.37:~/telesoin/

# Sur le VPS
cd ~/telesoin
docker load < telesoin-api.tar.gz && docker load < telesoin-ui.tar.gz
rm -f telesoin-*.tar.gz
docker images | grep telesoin
```

> 💡 **Deux étiquettes valent mieux qu'une, et cela ne coûte rien.** `latest` suffit à faire tourner
> le déploiement, mais **il ne nomme rien** : quand la version suivante prend ce nom, la précédente
> le perd, et un retour arrière suppose alors de reconstruire. Une seule archive peut porter les
> deux noms, comme ci-dessus.

---

## 7. Fichier `.env`

Il est **écrit à la main sur le VPS**, jamais transféré, jamais versionné.

```bash
cd ~/telesoin
cat > .env << 'EOF'
# ═════════════════ VINA TÉLÉSOIN — PRODUCTION ═════════════════

# ── Base de données ──
TELESOIN_BD_NOM=telesoin
TELESOIN_BD_UTILISATEUR=telesoin
TELESOIN_BD_MOTDEPASSE=REMPLACER          # openssl rand -hex 32 — propriétaire du schéma : migrations seulement
# Compte d'exécution de l'API (ADR-0114), distinct : il ne possède rien et ne peut rien créer (§ 7.1).
TELESOIN_BD_EXECUTION_UTILISATEUR=telesoin_execution
TELESOIN_BD_EXECUTION_MOTDEPASSE=REMPLACER   # openssl rand -hex 32, différent du précédent

# ── Interface ──
TELESOIN_ENVIRONNEMENT=production         # masque le bandeau « données non réelles »
TELESOIN_VERSION=1.0.0
TELESOIN_PORT_UI=4300                     # 4200 est pris par le CMS sur ce serveur

# ── Origines autorisées (CORS + politique de sécurité de contenu) ──
TELESOIN_ORIGINES_APPLICATION=https://telesoin.vinaitsolution.com

# ── Boîte de démonstration (US-644, US-651, ADR-0265) ──
# Courriels et textos simulés partent dans le Mailpit « courriel » de la pile (docker-compose.production.yml), jamais
# vers Internet. Les liens d'activation pointent vers TELESOIN_INVITATIONS_ADRESSE_PUBLIQUE, à défaut vers
# TELESOIN_ORIGINES_APPLICATION (à déclarer ici si celle-ci énumère plusieurs origines). Boîte : tunnel SSH vers
# 127.0.0.1:18025 (TELESOIN_PORT_BOITE_DE_DEMONSTRATION).
# TELESOIN_INVITATIONS_ADRESSE_PUBLIQUE=https://telesoin.vinaitsolution.com

# ── Serveur média ──
# L'IP PUBLIQUE du VPS, non 127.0.0.1 (§4.4).
TELESOIN_MEDIA_IP=51.222.86.37
TELESOIN_MEDIA_ADRESSE=wss://telesoin.vinaitsolution.com/media
TELESOIN_MEDIA_ORIGINE=wss://telesoin.vinaitsolution.com
TELESOIN_MEDIA_CLE=telesoin
TELESOIN_MEDIA_SECRET=REMPLACER           # openssl rand -hex 48
TELESOIN_PORT_MEDIA=7982                  # 7980/7981 sont pris par le projet de référence
TELESOIN_PORT_MEDIA_TCP=7981
TELESOIN_PORT_MEDIA_UDP=30300

# ── Fédération d'identité (ADR-0025) ──
# Adresse de retour déclarée chez chaque fournisseur d'identités (Entra ID…). Les secrets de
# client, un par établissement, s'ajoutent ici (OIDC_<ETABLISSEMENT>=…) et dans la section
# « environment » de l'API; l'écran d'exploitation ne les désigne que par « env:OIDC_<ETABLISSEMENT> ».
# Mise en place pas à pas (Entra ID, puis écran Exploitation › Identités) et ce qui est conservé (iss + sub,
# ADR-0158) : docs/XX977349-261102/analyse/02_architecture/16_federation_oidc_entra_id.md. Le Keycloak « à la forme
# d'Entra ID » (service entra-simule de telesoin/bac-a-sable/docker-compose.yml) ne s'installe jamais sur ce serveur.
TELESOIN_FEDERATION_RETOUR=https://telesoin.vinaitsolution.com/api/session/federation/retour

# ── Premier compte d'exploitation (premier démarrage seulement, ADR-0053) ──
# Une base neuve n'a aucun compte. Renseignez ces deux lignes, démarrez, connectez-vous et changez le mot
# de passe (exigé à la première connexion), puis RETIREZ-les du .env. Relancer avec elles ne change rien.
TELESOIN_EXPLOITANT_INITIAL=exploitation
TELESOIN_EXPLOITANT_MOT_DE_PASSE_PROVISOIRE=REMPLACER   # 12 caractères au moins

# ── Aide à l'interprétation (facultative) ──
# VIDE = rédacteur LOCAL : aucun renseignement de santé ne quitte le parc.
# C'est le réglage par défaut, et le bon (§1.3, §17).
ANTHROPIC_API_KEY=

# ── Sauvegardes chiffrées (§14) ──
TELESOIN_CLE_SAUVEGARDE=REMPLACER         # openssl rand -hex 32

# ── Coffre de clés et entrepôt des documents auto-hébergés (§7.2, ADR-0161) ──
# OVH n'a ni Azure Key Vault ni Azure Blob : OpenBao (« cles ») et MinIO (« documents »), profil
# « auto-heberge ». La surcharge deploiement/ovh/docker-compose.production.yml fixe les fournisseurs
# (openbao, s3) et EXIGE ces valeurs; sans elles, Compose refuse jusqu'au « config ».
TELESOIN_CLES_OPENBAO_ROLE_ID=REMPLACER      # openssl rand -hex 16 — identité AppRole de l'API
TELESOIN_CLES_OPENBAO_SECRET_ID=REMPLACER    # openssl rand -hex 32 — son secret
TELESOIN_DOCUMENTS_RACINE_CLE=REMPLACER      # openssl rand -hex 8 — compte racine MinIO (préparation seulement)
TELESOIN_DOCUMENTS_RACINE_SECRET=REMPLACER   # openssl rand -hex 32
TELESOIN_DOCUMENTS_S3_CLE=REMPLACER          # openssl rand -hex 8 — compte d'accès de l'API, limité au seau
TELESOIN_DOCUMENTS_S3_SECRET=REMPLACER       # openssl rand -hex 32
# Produite par l'initialisation unique (§7.2) : à ajouter APRÈS elle, jamais inventée.
# TELESOIN_CLES_PART_DE_DESCELLEMENT=
EOF

chmod 600 .env
```

> 🚨 **Ce bloc est un GABARIT : il ne doit jamais porter de secret réel.** Le dépôt en conserve
> l'historique, et un mot de passe qui y entre est un mot de passe **à changer**, pas à retirer.
> Les valeurs vivent dans `~/telesoin/.env` sur le serveur, en `chmod 600`, et nulle part ailleurs.
>
> Remplacer **tous** les `REMPLACER`. `openssl rand -hex` plutôt que `-base64` : la sortie hexadécimale
> n'engendre par construction aucun caractère à échapper.

> 🔑 **L'oubli est constaté au démarrage, jamais découvert en production.** Le `docker-compose.yml`
> déclare ses secrets en variables obligatoires (`${TELESOIN_BD_MOTDEPASSE:?…}`), et Compose
> interpole le fichier au chargement, pour **toutes** les commandes — `build` comprise :
>
> ```
> error while interpolating services.api.environment.TELESOIN_MEDIA_SECRET:
> required variable TELESOIN_MEDIA_SECRET is missing a value
> ```
>
> C'est voulu : une pile qui démarre avec un mot de passe vide est pire qu'une pile qui refuse de
> démarrer.

```bash
docker compose config >/dev/null && echo "configuration lisible"
```

---

### 7.1 Deux comptes de base de données — et la conversion d'une base existante

Depuis l'ADR-0114 (Devis 18.11), l'API ne se connecte plus sous le compte qui **possède** le schéma :

| Compte | Variable | Sert à | Peut |
|---|---|---|---|
| Propriétaire | `TELESOIN_BD_UTILISATEUR` / `TELESOIN_BD_MOTDEPASSE` | Migrations Liquibase au démarrage, sauvegardes (pgBackRest) | Tout sur le schéma |
| Exécution | `TELESOIN_BD_EXECUTION_UTILISATEUR` / `TELESOIN_BD_EXECUTION_MOTDEPASSE` | Toutes les requêtes de l'application | Lire et écrire des lignes, sous la RLS; ni DDL, ni désactivation de la RLS ou des déclencheurs d'ajout seul, ni table temporaire |

Le service `compte-d-execution` de la pile crée ce compte, ou le remet en conformité, **à chaque démarrage**, avant
l'API (`outils/sauvegarde/base/compte-d-execution.sh`). L'API refuse ensuite de démarrer si le compte qu'on lui donne a
des droits en trop, et dit lesquels (`GardeDuCompteDExecution`).

**Base neuve** : rien d'autre à faire que renseigner les deux variables ci-dessus.

**Base existante** (pile démarrée avant l'ADR-0114, l'API connectée en propriétaire) :

```bash
cd ~/telesoin
# 1. Ajouter TELESOIN_BD_EXECUTION_UTILISATEUR et TELESOIN_BD_EXECUTION_MOTDEPASSE au .env (bloc ci-dessus).
# 2. Récupérer les images et redémarrer : le service compte-d-execution s'exécute avant l'API.
docker compose -f docker-compose.yml -f docker-compose.production.yml up -d
docker compose logs compte-d-execution     # « Compte d'exécution « telesoin_execution » prêt »
docker compose logs api | grep "Compte d'exécution"   # « … séparé du propriétaire du schéma »
```

Le script est rejouable : rejoué avec un autre mot de passe, il le change; il retire toute appartenance du compte à un
autre rôle que `telesoin_application`. Il **refuse** (code 64 ou erreur SQL, rien n'est changé) : un compte nommé comme
le propriétaire, un mot de passe vide ou égal à celui du propriétaire, et un compte qui **possède déjà des objets** —
par exemple si une installation a été faite autrefois sous ce nom. Dans ce dernier cas, réattribuer d'abord ses objets
au propriétaire :

```bash
docker compose exec base psql -U telesoin -d telesoin -c 'reassign owned by telesoin_execution to telesoin'
```

Retour arrière : remettre `TELESOIN_BD_UTILISATEUR` dans l'environnement de l'API n'est plus admis en profil `prod`
(la garde refuse le propriétaire); un retour arrière passe par la version précédente de l'image et de la composition.

> 🔒 **La base se joint en TLS vérifié** (ADR-0116, Devis 16.9) : la pile démarre la base en `ssl=on`, rejette le
> clair, et l'API se connecte en `sslmode=verify-full` avec l'autorité du volume `certificats-d-essai`. En production,
> fournir le certificat de l'hébergeur (`TELESOIN_BD_CERTIFICAT`, `TELESOIN_BD_CLE`, `TELESOIN_BD_AUTORITE`); le profil
> `prod` refuse de démarrer sur une connexion en clair ou sans vérification du nom.

> 🔎 **Ce que la séparation ne fait pas** : l'API garde le secret du propriétaire pour les migrations de son démarrage.
> Sortir les migrations dans une tâche de déploiement distincte est la décision encore ouverte de l'ADR-0114.

### 7.2 Coffre de clés et entrepôt des documents — initialisation unique d'OpenBao

Le profil `prod` **exige** un coffre de clés (chiffrement au repos, ADR-0060) et un entrepôt des documents (pièces
jointes, ADR-0061). La production est sur Azure (Key Vault, Blob); **OVH n'a ni l'un ni l'autre** — c'est ce qui a
fait échouer le déploiement du 2026-11-27. Le serveur OVH emploie donc deux services **réels** auto-hébergés, du
profil Compose `auto-heberge` (ADR-0161) :

| Service | Produit | Rôle | Volume | Port (interne seulement) |
|---|---|---|---|---|
| `cles` | OpenBao 2.7.2, moteur `transit` | Une clé maîtresse par établissement; enveloppe les clés de données, ne les livre jamais | `donnees-cles` | 8200, TLS |
| `documents` | MinIO | Contenus chiffrés des pièces jointes, seau `telesoin-documents` sans versions | `donnees-documents` | 9000, TLS |
| `documents-preparation` | client `mc` | Crée le seau et le compte d'accès de l'API, limité à ce seau; rejouable | — | — |

> ⚠️ **À ne pas confondre** avec le `coffre` du profil `sauvegarde` (MinIO à verrou d'objet des sauvegardes,
> [02](02-sauvegardes-immuables-et-tls.md)) : autre service, autre usage, autres comptes.

Le choix tient à deux variables, que la surcharge OVH fixe : `TELESOIN_CLES_FOURNISSEUR=openbao` et
`TELESOIN_DOCUMENTS_FOURNISSEUR=s3`. Sans configuration complète du fournisseur choisi, l'API **refuse de démarrer
en nommant la propriété** qui manque, par exemple :

```
Démarrage refusé : le fournisseur de clés « openbao » exige telesoin.cles.openbao.role-id (variable TELESOIN_CLES_OPENBAO_ROLE_ID).
```

**Un coffre OpenBao démarre scellé** : il ne déchiffre rien tant qu'on ne lui remet pas sa part de descellement. Il
faut donc l'**initialiser une fois**, avant le premier démarrage de l'API, et ranger le résultat **hors du dépôt et
hors du serveur** :

```bash
cd ~/telesoin
COMPOSE="docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge"

# 1. Le coffre seul (et le certificat d'essai qu'il attend) : il démarre scellé, vierge.
$COMPOSE build certificats-d-essai          # l'outillage porte le script de préparation des documents
$COMPOSE up -d cles
$COMPOSE exec cles bao status               # « Initialized false », « Sealed true » : attendu

# 2. Initialisation unique : la part et le jeton racine (révoqué aussitôt) vont dans un fichier 0600,
#    refusé s'il existe déjà ou s'il est dans un dépôt git.
mkdir -p ~/telesoin-sequestre && chmod 700 ~/telesoin-sequestre
deploiement/ovh/initialiser-le-coffre-de-cles.sh ~/telesoin-sequestre/initialisation-cles.json
# → « Ajoutez au .env du serveur : TELESOIN_CLES_PART_DE_DESCELLEMENT=… »

# 3. Ajouter la ligne au .env, puis démarrer la pile (§9) : le coffre se descelle seul, à chaque démarrage.
```

Ce que fait l'initialisation (`outils/cles/initialiser-le-coffre-de-cles.sh`, dans le conteneur) : une part de
descellement (seuil 1), le moteur `transit`, la méthode AppRole et la politique de l'API (`outils/cles/
politique-telesoin-api.hcl` : clés `telesoin-*`, chiffrer, déchiffrer — ni export, ni sauvegarde de clé, ni
administration), l'identité de l'API (`TELESOIN_CLES_OPENBAO_ROLE_ID` et `_SECRET_ID` du `.env`), puis la
**révocation du jeton racine**. Relancée sur un coffre déjà initialisé, elle refuse (code 3) : une seconde
initialisation exigerait d'effacer le volume, donc **toutes les clés**.

> 🚨 **Le fichier d'initialisation est le séquestre du coffre.** Sans la part, un coffre redémarré ne se descelle
> plus, et **toutes les données chiffrées deviennent illisibles** — sauvegardes de la base comprises. Le copier dans le
> gestionnaire de secrets de l'équipe (ou un support hors ligne), vérifier la copie, **puis l'effacer du serveur**.

> ⚠️ **Limite de démonstration, assumée** : la part vit dans le `.env` et dans l'environnement du conteneur `cles`.
> Quiconque lit le `.env` **et** le volume `donnees-cles` déchiffre tout. Une production auto-hébergée descellerait
> par un module matériel ou à la main, par plusieurs détenteurs de parts (seuil ≥ 2) — jamais par une variable. C'est
> une des raisons pour lesquelles ce serveur n'est pas l'hébergement de production (§18).

**Opérations d'exploitation sur le coffre.** Le jeton racine est révoqué : toute administration commence par en
régénérer un avec la part (`bao operator generate-root`, procédure en trois commandes, consignée), et finit par sa
révocation.

| Geste | Commande (dans `$COMPOSE exec cles sh`, `BAO_TOKEN` = jeton racine régénéré) |
|---|---|
| Désactiver une version compromise (après une rotation à l'écran « Clés ») | `bao write transit/keys/telesoin-<établissement>/config min_decryption_version=<N>` |
| Remplacer le secret AppRole de l'API | `bao write auth/approle/role/telesoin-api/custom-secret-id secret_id=-` (lu sur l'entrée), puis `.env` et redémarrage de l'API, puis `bao write auth/approle/role/telesoin-api/secret-id-accessor/destroy secret_id_accessor=<ancien>` |
| Constater l'état | `bao status` (sans jeton) |

## 8. Le fichier de composition

Le `docker-compose.yml` du dépôt convient à la production **avec une surcharge**, qui ajoute ce qui dépend de la
machine et de l'absence d'Azure :

| Ajout | Pourquoi | Où |
|---|---|---|
| `mem_limit` sur chaque service | Sans limite, le tas de la JVM se dimensionne sur la mémoire de l'**hôte** | §2.2 |
| Réseau partagé avec le nginx central | Sans lui, `nginx -t` échoue sur `host not found in upstream` | §10.1 |
| Rotation des journaux | Sans elle, le disque se remplit et la base s'arrête | §9.3 |
| Coffre de clés OpenBao et entrepôt MinIO (profil `auto-heberge`), secrets exigés | Sans eux, l'API refuse de démarrer sous `prod` | §7.2 |
| `TELESOIN_CONTEXTES_BD=production,demo` | Le serveur de démonstration porte le jeu de démonstration | — |

**La surcharge est versionnée** : `deploiement/ovh/docker-compose.production.yml`. Elle n'est plus écrite à la main
sur le serveur (version 2.0 de ce guide) : un fichier recopié diverge sans que rien ne le dise, et c'est exactement ce
qu'il fallait pouvoir **répéter** avant de déployer (§15.1). `outils/verifier-compose.sh` la valide avec le fichier
du dépôt, tous profils compris.

> 🗺️ **Cartographie de démonstration (ADR-0164, ADR-0212, US-612).** La surcharge OVH reprend OSRM, VROOM,
> Nominatim et le fond de carte sous un profil **éteint par défaut**. Pour l'allumer sur un palier, faire une fois,
> depuis un poste :
>
> ```bash
> bac-a-sable/preparer-la-cartographie.sh                                # graphe OSRM, extrait des adresses
> bac-a-sable/tuiles/generer-les-tuiles.sh bac-a-sable/donnees/tuiles   # fond de carte et glyphes
> deploiement/ovh/deposer-la-cartographie.sh deploy@<hôte> telesoin     # dépôt, .env, démarrage
> ```
>
> Les données vont dans `~/telesoin/cartographie`, hors des livraisons. Le `.env` reçoit
> `TELESOIN_PROFIL_CARTOGRAPHIE=auto-heberge`, `TELESOIN_CARTOGRAPHIE_DONNEES` et `TELESOIN_FOND_DE_CARTE`, sans
> écraser une valeur déjà posée.
>
> - **Liens en TLS (ADR-0277) :** l'API joint les moteurs par leurs relais (`geocodeur-tls`, `itineraires-tls`,
>   `optimiseur-tls`, port 8443). Le certificat est vérifié contre l'autorité de `certificats-cartographie`, distincte
>   de celle des autres services. La surcharge **dérive** les `TELESOIN_ROUTES_*` de l'interrupteur : celles du
>   `.env` (en `http://`, dépôt du 2026-12-10) sont ignorées. Elles peuvent être retirées. OSRM n'écoute que sur sa
>   boucle locale. Nominatim (8080) et VROOM (3000) écoutent encore sur le réseau interne, sans autre appelant.
>
> - **Budget :** environ 0,45 Go de mémoire résidente (limites 96 / 192 / 640 Mio), 1,7 Go d'image Nominatim et
>   0,4 Go de base de géocodage.
> - **Premier démarrage :** le géocodeur importe l'extrait, ce qui prend quelques minutes.
> - **Service de production au Canada :** reste à retenir (question 6.1, E-11).
> - **Profil éteint :** l'écran des routes dit que la planification est indisponible.

> 🔁 **Serveur déjà en place avec l'ancienne surcharge `~/telesoin/docker-compose.production.yml`** : la retirer
> (`mv docker-compose.production.yml docker-compose.production.yml.ancien`) une fois la nouvelle employée (§15.2).

> 🔎 **Seuls `ui` et `media` rejoignent le réseau du relais.** `base` et `api` restent dans le seul
> réseau interne : ni le nginx central, ni aucune autre application du serveur ne peut les joindre,
> et une compromission voisine ne donne pas accès à la base de données de santé. C'est la même règle
> que pour le pare-feu — refus par défaut, ouverture nommée.
>
> **Il serait plus court de faire entrer nginx dans `telesoin_interne`**, et cela fonctionne. Mais
> nginx atteindrait alors l'API et la base directement, sans passer par aucun des contrôles qui les
> protègent. Un réseau de contact dédié coûte quatre lignes et retire cette possibilité.

---

## 9. Démarrage

```bash
cd ~/telesoin
COMPOSE="docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge"
$COMPOSE up -d             # après l'initialisation unique du coffre (§7.2)
$COMPOSE ps                # « healthy » pour base, cles, api et ui; documents-preparation « Exited (0) »
```

L'ordre n'est pas à orchestrer : il est **déclaré**. `api` attend que `base` réponde à `pg_isready`, que `cles`
soit **descellé** (sa sonde n'est verte qu'alors) et que `documents-preparation` ait préparé le seau ;
`ui` attend que `api` réponde à sa sonde de disponibilité, laquelle n'est verte qu'**une fois les
migrations Liquibase appliquées**. Un `up -d` qui rend la main avec `ui` en `healthy` signifie donc
que le schéma est à jour.

> ⏳ **La sonde de l'API laisse 60 secondes de démarrage** avant de compter un échec : c'est le temps
> du premier démarrage de la JVM avec les migrations. Ne pas conclure à une panne avant.

```bash
# L'API n'est publiée sur aucune interface : on l'interroge depuis le réseau interne
docker compose exec ui wget -qO- http://api:8080/actuator/health
# {"status":"UP"}
```

### 9.1 Vérifier ce qui n'est **pas** exposé

Le cloisonnement ne se déduit pas du fichier de composition : il se constate.

```bash
docker compose ps --format 'table {{.Service}}\t{{.Ports}}'
```

`base` et `api` ne doivent afficher **aucun mappage vers l'hôte**. S'ils en montrent un, la base de
données est joignable depuis l'extérieur, et le pare-feu du §4.2 est la seule chose qui l'en empêche
encore.

```bash
# Contre-épreuve depuis la machine de développement, pare-feu compris
nc -zv telesoin.vinaitsolution.com 5432    # doit échouer
nc -zv telesoin.vinaitsolution.com 8080    # doit échouer
```

### 9.2 Ce que les conteneurs ne peuvent pas faire

Ces contraintes sont déclarées dans le `docker-compose.yml` et dans les images ; elles sont
rappelées ici parce qu'elles expliquent des messages qu'on prendrait autrement pour des pannes.

| Contrainte | Où | Conséquence visible |
|---|---|---|
| `read_only: true` sur l'API | composition | Toute écriture hors `/tmp` échoue — c'est voulu |
| `no-new-privileges` | les trois services | Aucune escalade par binaire *setuid* |
| Exécution sans root | images `api` et `ui` | L'interface écoute sur **8080**, jamais sur 80 |
| `MaxRAMPercentage=58` | surcharge `docker-compose.production.yml` (l'image fixe 75) | La JVM suit la limite du conteneur — **si elle existe** (§2.2). À 1500 Mio, 75 % laissaient trop peu au hors-tas : le noyau a tué l'API sous charge (2026-12-15) |

L'interface lit sa configuration — racine de l'API, environnement, version, origine du serveur média
— **au démarrage du conteneur**, non à la compilation. La même image passe donc de la recette à la
production sans être reconstruite : changer `TELESOIN_MEDIA_ORIGINE` demande un
`docker compose up -d ui`, pas un `build`.

### 9.3 Journaux

Le pilote de journalisation par défaut de Docker ne tourne pas : sur un serveur qui vit des mois, le
fichier grossit jusqu'à remplir le disque — et **une base de données sur un disque plein s'arrête**.
La surcharge du §8 le règle pour l'API ; à déclarer une fois pour toutes pour le reste de la
machine :

```json
{
  "log-driver": "json-file",
  "log-opts": { "max-size": "10m", "max-file": "5" }
}
```

```bash
sudo nano /etc/docker/daemon.json
sudo systemctl restart docker && docker compose up -d
```

```bash
docker compose logs -f api                        # suivre
docker compose logs --since 1h api | grep -i erreur
```

---

## 10. Nginx — relais central

VINA TÉLÉSOIN se co-héberge avec les autres projets (§12) : le `vina_nginx` central assure la
terminaison TLS. Il n'y a **rien à installer** — seulement un bloc à ajouter à sa configuration.

### 10.0 Où vit la configuration

| | |
|---|---|
| **Fichier à éditer, sur l'hôte** | `~/vina-cms/nginx/prod.conf` |
| **Chemin vu par le conteneur** | `/etc/nginx/conf.d/default.conf` |
| **Conteneur** | `vina_nginx` |

C'est le **même fichier** : le premier est monté sur le second. Les messages de `nginx -t`
désignent le chemin du conteneur et des numéros de ligne — ils se lisent donc dans
`prod.conf`, à la même ligne.

```bash
ssh deploy@51.222.86.37
cd ~/vina-cms/nginx
cp prod.conf prod.conf.$(date +%Y%m%d-%H%M%S)     # avant toute modification
nano prod.conf
```

> 📌 **Copier avant d'éditer.** Ce fichier sert *tous* les projets du serveur. Une erreur y prive
> tout le monde de son relais, et `nginx -s reload` ne dit pas laquelle des dix applications vient
> de tomber.

### 10.1 Joindre les deux piles — **avant** de recharger nginx

Les deux piles sont deux projets Docker distincts, donc **deux réseaux distincts**. Tant que
`vina_nginx` n'est pas sur celui de TÉLÉSOIN, il ne résout ni `telesoin-ui-1` ni `telesoin-media-1`,
et le rechargement échoue sèchement :

```
nginx: [emerg] host not found in upstream "telesoin-media-1"
nginx: configuration file /etc/nginx/nginx.conf test failed
```

Ce n'est pas une faute de frappe dans le bloc : **nginx résout les noms d'amont au chargement de la
configuration**, pas à la première requête. Un nom introuvable l'empêche donc de démarrer — et comme
ce nginx sert *tous* les projets, un TÉLÉSOIN arrêté emporterait le CMS avec lui. Le §10.3 corrige
ce couplage.

> 🚨 **Démarrer TÉLÉSOIN d'abord, et vérifier que les conteneurs TOURNENT** (§9). L'existence du
> réseau ne prouve rien : `docker compose up` crée les réseaux **avant** les conteneurs, et ils
> survivent à un démarrage qui échoue ensuite — image absente, port déjà pris, `.env` incomplet. On
> se retrouve alors avec `telesoin_interne` et `telesoin_partage` bien présents, aucun conteneur
> dedans, et un nginx qui refuse de recharger sur `host not found` malgré un raccordement correct.
>
> ```bash
> docker ps -a --filter name=telesoin --format 'table {{.Names}}\t{{.Status}}'
> docker network inspect telesoin_partage --format '{{range .Containers}}{{.Name}} {{end}}'
> ```
>
> Le second doit nommer `telesoin-ui-1` et `telesoin-media-1`. S'il ne rend rien, le problème est
> dans la pile, pas dans nginx.

```bash
docker network ls | grep telesoin          # → telesoin_interne  telesoin_partage
docker network connect telesoin_partage vina_nginx
docker exec vina_nginx nginx -t            # doit passer, avertissements compris
```

> ⚠️ **`telesoin_partage`, pas `telesoin_interne`.** Les deux résolvent `telesoin-ui-1` et
> `telesoin-media-1`, et nginx se rechargera dans les deux cas. Mais `telesoin_interne` porte aussi
> `telesoin-api-1` et `telesoin-base-1` : y faire entrer nginx lui donne un accès direct à l'API et
> à la base de données de santé, sans passer par aucun des contrôles qui les protègent. Si la
> liaison a déjà été faite sur `telesoin_interne`, la déplacer :
>
> ```bash
> docker network disconnect telesoin_interne vina_nginx
> docker network connect    telesoin_partage vina_nginx
> ```

### 10.2 Rendre la liaison durable

`docker network connect` survit à un redémarrage du conteneur, **pas à sa recréation** : le premier
`docker compose up -d` du CMS la perd, et nginx refuse de repartir. Déclarer le réseau dans le
`compose.yml` du CMS :

```yaml
services:
  nginx:
    networks: [default, telesoin]

networks:
  telesoin:
    external: true
    name: telesoin_partage
```

> ⚠️ **`external: true` exige que le réseau existe déjà.** Sur le VPS, c'est le cas dès que la pile
> TÉLÉSOIN a démarré une fois ; mais si le CMS redémarre alors que TÉLÉSOIN a été *supprimé*
> (`docker compose down`), nginx ne repart pas. Un simple `docker compose stop` ne détruit rien et
> ne pose pas ce problème — c'est la raison d'employer `stop` plutôt que `down` sur ce serveur.

### 10.3 Ne pas laisser un projet arrêté empêcher nginx de démarrer

Avec un nom littéral dans `proxy_pass`, l'amont doit être résolvable au chargement. Avec une
**variable**, nginx diffère la résolution à la requête : il démarre même si TÉLÉSOIN est arrêté, et
rend un 502 sur ce seul sous-domaine au lieu de priver tous les projets de leur relais.

> 🚨 **Ce n'est pas un substitut au §10.1.** La variable change *quand* la résolution échoue, pas
> *si* elle réussit. Sans le raccordement au réseau, nginx démarrera — et rendra 502 sur TÉLÉSOIN,
> indéfiniment. Les deux gestes sont nécessaires, et le §10.1 est celui qui fait fonctionner le
> site.

```nginx
resolver 127.0.0.11 valid=10s;               # le résolveur interne de Docker

location /media/ {
    set $telesoin_media telesoin-media-1:7880;
    # Avec une variable, nginx ne retire plus le préfixe de « location » tout seul :
    # sans cette réécriture, LiveKit recevrait « /media/rtc » et répondrait 404.
    rewrite ^/media/(.*)$ /$1 break;
    proxy_pass http://$telesoin_media;
}

location / {
    set $telesoin_ui telesoin-ui-1:8080;
    proxy_pass http://$telesoin_ui;          # sans partie d'URI : l'adresse d'origine passe telle quelle
}
```

> 🔎 **Les ports sont ceux *internes* aux conteneurs** — 8080 pour l'interface, 7880 pour le média —
> et non ceux publiés sur l'hôte (4300 et 7982). Passer par le réseau Docker court-circuite la
> publication ; reprendre les ports de l'hôte donnerait un « connection refused » aussi obscur que
> le message du §10.1.

### 10.4 Bloc de service

```nginx
# ── VINA TÉLÉSOIN ────────────────────────────────────────────────
server {
    listen 443 ssl;
    http2 on;
    server_name telesoin.vinaitsolution.com;

    ssl_certificate     /etc/letsencrypt/live/vinaitsolution.com/fullchain.pem;
    ssl_certificate_key /etc/letsencrypt/live/vinaitsolution.com/privkey.pem;
    ssl_protocols       TLSv1.2 TLSv1.3;
    ssl_ciphers         HIGH:!aNULL:!MD5;

    add_header X-Frame-Options "DENY" always;
    add_header X-Content-Type-Options "nosniff" always;
    add_header Referrer-Policy "strict-origin-when-cross-origin" always;
    add_header Strict-Transport-Security "max-age=31536000; includeSubDomains" always;

    # Le film de démonstration pèse une trentaine de mégaoctets ; les téléversements
    # de l'application, eux, restent modestes.
    client_max_body_size 40m;

    resolver 127.0.0.11 valid=10s;

    # ── Signalisation du serveur média (WebSocket) ──
    # « /media » plutôt que le port en direct : le navigateur n'ouvre ainsi qu'une
    # seule origine, et la politique de sécurité de contenu n'a qu'un hôte à autoriser.
    location /media/ {
        set $telesoin_media telesoin-media-1:7880;
        rewrite ^/media/(.*)$ /$1 break;
        proxy_pass http://$telesoin_media;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        # Un appel dure ; une minute de silence ne signifie pas que la liaison est morte.
        proxy_read_timeout 3600s;
        proxy_send_timeout 3600s;
    }

    # ── Voie temps réel de l'application (messagerie, appels entrants) ──
    location /ws/ {
        set $telesoin_ws telesoin-ui-1:8080;
        proxy_pass http://$telesoin_ws;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_read_timeout 3600s;
    }

    # ── Application (l'interface relaie elle-même /api vers l'API) ──
    location / {
        set $telesoin_ui telesoin-ui-1:8080;
        proxy_pass http://$telesoin_ui;
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
    }
}
```

### 10.5 Le bloc HTTP `:80` — à étendre, non à dupliquer

Le serveur porte **un seul** bloc d'écoute en clair, partagé par tous les projets : il sert le défi
ACME et redirige tout le reste vers HTTPS. Il ne faut donc pas en ajouter un second — seulement
inscrire le nouveau nom dans son `server_name` :

```nginx
server {
    listen 80;
    server_name vinaitsolution.com www.vinaitsolution.com api.vinaitsolution.com
                admin.vinaitsolution.com facture.vinaitsolution.com
                transport.vinaitsolution.com contrat.vinaitsolution.com
                sante.vinaitsolution.com webmail.vinaitsolution.com
                telesoin.vinaitsolution.com;          # ← ajouté

    location /.well-known/acme-challenge/ { root /var/www/certbot; }
    location / { return 301 https://$host$request_uri; }
}
```

> 🚨 **Sans cette ligne, le certificat ne peut pas être émis.** Let's Encrypt vérifie le domaine en
> demandant un fichier sur le port 80 : si `telesoin.vinaitsolution.com` n'y est pas déclaré, nginx
> sert le bloc par défaut, le défi échoue, et certbot rapporte une erreur d'autorisation qui ne
> nomme jamais la cause. **Étendre le `server_name` avant de lancer certbot** (§11).

### 10.6 Appliquer

```bash
docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload
curl -I https://telesoin.vinaitsolution.com      # → HTTP/2 200
```

> ⚠️ `nginx -t` **avant** `reload`, toujours : un rechargement n'applique la configuration que si
> elle est valide, mais une erreur non lue laisse l'ancienne en place — et l'on croit avoir déployé.

> 🔎 **Les avertissements ne bloquent pas.** `the "listen ... http2" directive is deprecated` et
> `protocol options redefined for 0.0.0.0:443` sont des avis de nginx 1.25 et suivants : le premier
> demande `listen 443 ssl;` suivi de `http2 on;`, le second signale que `ssl_protocols` et
> `ssl_ciphers` sont redéfinis par plusieurs blocs `server` partageant la même adresse d'écoute —
> seule la définition du premier bloc s'applique. **Seules les lignes `[emerg]` arrêtent nginx** ;
> c'est la dernière du test qu'il faut lire, pas la première.

---

## 11. Certificats SSL

> Terminaison TLS éprouvée (versions refusées, HSTS) : [02-sauvegardes-immuables-et-tls.md](02-sauvegardes-immuables-et-tls.md) §7.

Sur un serveur mutualisé où un certificat couvre déjà d'autres sous-domaines, **l'étendre** plutôt
qu'en créer un second :

**Lire d'abord ce que le certificat couvre déjà** — c'est cette liste qu'il faut reproduire, et non
celle écrite dans un guide :

```bash
docker run --rm -v /home/deploy/vina-cms/certbot/conf:/etc/letsencrypt \
  certbot/certbot certificates
```

Puis l'étendre, en reprenant **tous** les noms rendus par la commande ci-dessus, **plus** celui de
TÉLÉSOIN :

```bash
docker run --rm \
  -v /home/deploy/vina-cms/certbot/conf:/etc/letsencrypt \
  -v /home/deploy/vina-cms/certbot/www:/var/www/certbot \
  certbot/certbot \
  certonly --webroot -w /var/www/certbot \
  --cert-name vinaitsolution.com --expand \
  -d vinaitsolution.com \
  -d www.vinaitsolution.com \
  -d api.vinaitsolution.com \
  -d admin.vinaitsolution.com \
  -d facture.vinaitsolution.com \
  -d transport.vinaitsolution.com \
  -d contrat.vinaitsolution.com \
  -d sante.vinaitsolution.com \
  -d webmail.vinaitsolution.com \
  -d telesoin.vinaitsolution.com \
  --email admin@vinaitsolution.com --agree-tos --no-eff-email
```

> 🚨 **`--expand` REMPLACE la liste complète des domaines du certificat.** Omettre un sous-domaine
> déjà couvert le **retire** : le site correspondant tombe en `ERR_CERT_COMMON_NAME_INVALID` dès la
> nouvelle émission, et l'on cherche la panne du côté du site tombé, pas du côté de celui qu'on
> venait d'ajouter. La liste ci-dessus est celle du serveur au **2026-08-31** ; la relire avec
> `certbot certificates` avant chaque extension, plutôt que la recopier d'ici.

> ⚠️ **Le nom d'hôte de TÉLÉSOIN doit être tranché avant cette commande.** Le certificat porte déjà
> `sante.vinaitsolution.com`. Si c'est ce nom qui sert la plateforme, il n'y a **rien à étendre** —
> et c'est alors `sante` qu'il faut employer partout dans ce guide, à la place de `telesoin`. Servir
> le même produit sous deux noms n'est pas neutre : les origines autorisées
> (`TELESOIN_ORIGINES_APPLICATION`) et celles du serveur média sont déclarées **par nom**, et
> l'application refuse ce qui n'y figure pas.

> 🚨 **Ne pas employer `docker compose run --rm certbot certonly …`** si le service `certbot` du
> compose définit un `entrypoint` de boucle de renouvellement : `certonly` lui est alors passé comme
> un argument **ignoré**, et aucun certificat n'est émis — sans erreur. Utiliser `docker run` avec
> l'image `certbot/certbot`, comme ci-dessus.

Recharger nginx pour qu'il serve le certificat étendu — une émission ne suffit pas, le processus
garde l'ancien en mémoire :

```bash
docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload
```

```bash
echo | openssl s_client -connect telesoin.vinaitsolution.com:443 \
  -servername telesoin.vinaitsolution.com 2>/dev/null \
  | openssl x509 -noout -dates -ext subjectAltName
```

---

## 12. Co-hébergement avec les applications déjà en place

Le serveur héberge déjà plusieurs applications derrière **un nginx central unique** (`vina_nginx`).

| Application | Conteneurs joints au réseau du relais |
|---|---|
| Vina CMS | `vina_nginx`, `showcase`, `cms-backend` |
| freelance-invoicing | `freelance-frontend`, `freelance-backend` |
| bus-ecole | `busecole-frontend`, `busecole-backend` |
| contractuelle_contrat | `contrat-frontend`, `contrat-backend` |
| Plateforme Assemblée nationale | `assnat-web` |
| IA mutualisée | `vina_ollama` |
| **VINA TÉLÉSOIN** | **`telesoin-ui-1`, `telesoin-media-1`** *(eux seuls)* |

**`telesoin-api-1` et `telesoin-base-1` ne rejoignent aucun réseau partagé.** Aucune autre
application du serveur ne peut les joindre, et une compromission voisine ne donne pas accès aux
dossiers de santé.

### 12.1 Conflits de ports — le cas réel de ce serveur

| Port | Occupé par | Conséquence pour TÉLÉSOIN |
|---|---|---|
| 4200 | CMS | `TELESOIN_PORT_UI=4300` |
| 7880, 7881 | projet de référence | `TELESOIN_PORT_MEDIA=7982` |
| 30100–30200/UDP | projet de référence | `TELESOIN_PORT_MEDIA_UDP=30300` |

> ⚠️ **Deux piles média sur la même machine ne se partagent pas un port**, et l'erreur ne se lit
> qu'au démarrage du conteneur — pas dans `docker compose config`.

### 12.2 Budget mémoire du serveur mutualisé

**Avant de démarrer, vérifier ce qui tourne réellement** — une pile arrêtée ne figure dans aucun
relevé :

```bash
docker stats --no-stream --format "table {{.Name}}\t{{.MemUsage}}\t{{.MemPerc}}" | sort -k2 -h -r
free -h
```

> ✅ **La plateforme demande ≈ 670 Mio mesurés au repos** (§2.1) — c'est peu. **Le risque n'est pas
> sa consommation, c'est son plafond** : sans `mem_limit`, la JVM de l'API se réserve 75 % de la
> mémoire de l'hôte (§2.2). Sur un serveur partagé, c'est la seule ligne du §8 qu'il ne faut pas
> omettre.

### 12.3 Fournisseur d'identités de démonstration : le Keycloak de VinaSign (US-631, ADR-0235)

La connexion fédérée (OIDC, multifacteur obligatoire) se démontre contre **le Keycloak que VinaSign
exploite déjà** sur ce serveur (`vinasign-keycloak`, Keycloak 26.3, base `vinasign-db`,
`https://id.vinasign.vinaitsolution.com`, plafond 768 Mio). Aucune seconde instance : la mémoire
de l'hôte ne le permet pas (§12.2).

| Élément | Emplacement |
|---|---|
| Royaumes versionnés (un par établissement : `telesoin-sq-cn`, `telesoin-sq-at`) | `telesoin/deploiement/ovh/keycloak/royaumes/` |
| Comptes de démonstration (sans secret, mêmes identifiants que Télésoin) | `telesoin/deploiement/ovh/keycloak/utilisateurs-de-demonstration.json` |
| Thème de connexion VINA (`vina-telesoin`, parent `keycloak.v2`) | `telesoin/deploiement/ovh/keycloak/theme/` → hôte : `~/telesoin/keycloak/themes/vina-telesoin` |
| Surcharge compose qui monte le thème | `docker-compose.theme-telesoin.yml`, copiée à côté du compose de VinaSign |
| Secrets (mot de passe et graine TOTP des comptes de démo) | hôte seulement : `~/telesoin/keycloak/secrets-de-demonstration.env` (0600) |
| Secrets clients OIDC | hôte seulement : `~/telesoin/.env` (`TELESOIN_OIDC_DEMO_SQ_CN`, `TELESOIN_OIDC_DEMO_SQ_AT`), lus par l'API sous `env:…` |
| Sauvegardes prises avant chaque import | hôte : `~/sauvegardes/keycloak-vinasign/<horodatage UTC>/` (`pg_dump -Fc` de la base `keycloak` + export de chaque royaume) |

**Rejouer** (idempotent; ne touche jamais aux royaumes `vinasign` ni `master` — le script refuse
tout royaume hors `telesoin-*`) :

```bash
cd telesoin/deploiement/ovh/keycloak
./deposer-les-royaumes.sh deploy@51.222.86.37 importer          # sauvegarde, puis crée ou met à jour
./deposer-les-royaumes.sh deploy@51.222.86.37 monter-le-theme   # REDÉMARRE vinasign-keycloak (une fois)
TELESOIN_EXPLOITATION_MOT_DE_PASSE=… ./deposer-les-royaumes.sh deploy@51.222.86.37 declarer-les-fournisseurs
./deposer-les-royaumes.sh deploy@51.222.86.37 reinitialiser telesoin-sq-cn inf.cote   # remet un compte à l'état versionné
```

> ⚠️ **`monter-le-theme` redémarre le Keycloak de VinaSign** : la connexion à VinaSign est
> interrompue le temps du démarrage (≈ 1 min). Ne le relancer que si la surcharge compose change.
> Une modification de gabarit ou de message du thème, en revanche, n'est prise en compte qu'après
> un redémarrage (cache de thème en mode production).

> ⚠️ **La surcharge survit aux livraisons de VinaSign** seulement si son `deployer.sh` l'inclut
> (branche VinaSign `telesoin-theme-keycloak`, non fusionnée). Tant qu'elle ne l'est pas, une
> livraison de VinaSign recrée `vinasign-keycloak` sans le thème : les royaumes Télésoin
> retombent alors sur le thème par défaut de Keycloak, sans perte de fonction.

> ⚠️ **Les secrets clients n'atteignent l'API qu'après son redéploiement par la chaîne** : la
> compose de production transmet `TELESOIN_OIDC_DEMO_*` depuis `~/telesoin/.env`. Ne jamais
> redémarrer l'API à la main pour cela.

> ⛔ **Prérequis hors de Télésoin : la route du relais nginx central.** Le bloc
> `id.vinasign.vinaitsolution.com` de `~/vina-cms/nginx/prod.conf` ne publie que
> `/realms/vinasign` et `/resources`; les royaumes `telesoin-*` y répondent 404 — pour le navigateur
> **et pour l'API de Télésoin**, qui joint le fournisseur par son adresse publique. La correction est
> versionnée dans la référence de VinaSign (`deploy/ovh/nginx/vinasign.conf`, branche
> `telesoin-theme-keycloak`) : `location ~ ^/(realms/(vinasign|telesoin-[a-z0-9-]+)|resources)/`
> (`/realms/master` et `/admin` restent à 404). Elle s'applique au fichier de l'hôte, puis
> `docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload` (rechargement sans
> coupure, comme le renouvellement de certificat de VinaSign). **Déclarer les fournisseurs dans
> Télésoin seulement après** cette route et le redéploiement de l'API : avant, les boutons « Se
> connecter avec … » mèneraient à une erreur.

Contrôles après import ou redémarrage :

```bash
docker inspect -f '{{.State.Health.Status}}' vinasign-keycloak                    # healthy
curl -fsS https://id.vinasign.vinaitsolution.com/realms/vinasign/.well-known/openid-configuration >/dev/null
curl -fsS https://id.vinasign.vinaitsolution.com/realms/telesoin-sq-cn/.well-known/openid-configuration >/dev/null
docker stats --no-stream vinasign-keycloak                                          # sous 768 Mio
```

L'e2e `telesoin-ui/e2e/ovh/connexion-federee-ovh.spec.ts` (cas `connexion-federee-ovh.cas.md`)
rejoue le parcours complet, filmé, avec axe-core à chaque largeur de référence.

### 12.4 Identité numérique citoyenne SIMULÉE (US-649, US-651, ADR-0264)

Les usagers et les proches peuvent activer leur compte, puis se connecter, par une identité numérique
gouvernementale. Tant que l'entente avec le ministère de la Cybersécurité et du Numérique manque (⛔), la
démonstration emploie un **royaume Keycloak simulé**, `telesoin-citoyen`, dans le même Keycloak de VinaSign
(§ 12.3).

Ce royaume porte la marque VINA. Il est affiché « SIMULATION » et ne reprend jamais la marque gouvernementale. Ses
jetons ont la forme attendue d'un fournisseur gouvernemental OIDC : `sub` opaque et `acr` porteur du niveau de
garantie (`urn:vina:sqin-simule:garantie:1` à `3`), sans courriel ni nom.

| Élément | Emplacement |
|---|---|
| Royaume versionné | `telesoin/deploiement/ovh/keycloak/royaumes/telesoin-citoyen.json` (client `telesoin`, PKCE S256, retour exact `https://telesoin.vinaitsolution.com/api/session/identite-numerique/retour`, portée `openid` seule) |
| Comptes citoyens simulés (sans second facteur : la garantie en tient lieu) | `utilisateurs-de-demonstration.json`, royaume `telesoin-citoyen` : `citoyen.garantie3`, `citoyen.garantie2`, `citoyen.garantie1` |
| Secret du client | hôte seulement : `~/telesoin/.env` (`TELESOIN_OIDC_DEMO_CITOYEN`), tiré par `importer`, lu par l'API sous `env:TELESOIN_OIDC_DEMO_CITOYEN` |
| Adresse de retour de l'API | dérivée de `TELESOIN_FEDERATION_RETOUR`; `TELESOIN_IDENTITE_NUMERIQUE_RETOUR` seulement pour la forcer |

**Rejouer** :

```bash
cd telesoin/deploiement/ovh/keycloak
./deposer-les-royaumes.sh deploy@51.222.86.37 importer                       # crée ou met à jour telesoin-citoyen
TELESOIN_EXPLOITATION_MOT_DE_PASSE=… ./deposer-les-royaumes.sh deploy@51.222.86.37 declarer-l-identite-numerique
```

`declarer-l-identite-numerique` déclare et active l'identité numérique pour SQ-CN et SQ-AT, avec un minimum de
garantie de `…:garantie:2`. Elle passe par `PUT /api/exploitation/etablissements/{code}/federation-citoyenne`, le même
geste que l'écran Exploitation → Identités de l'établissement. Avec `citoyen.garantie1`, l'activation est refusée
(garantie insuffisante), ce qui montre la règle.

> ⚠️ Mêmes prérequis qu'au § 12.3 : la route nginx `telesoin-[a-z0-9-]+` publie déjà `/realms/telesoin-citoyen`.
> L'API doit avoir été redéployée par la chaîne pour recevoir `TELESOIN_OIDC_DEMO_CITOYEN`. Déclarer seulement
> ensuite.

> ⚠️ **Préparé, non déployé** : ces fichiers ont été vérifiés contre un Keycloak 26 de Testcontainers
> (`IdentiteNumeriqueSurKeycloakTest`), pas encore sur l'hôte OVH.

---

## 13. Vérification — celles qui comptent vraiment

`curl -I` ne prouve presque rien : le site répond 200 avec une base vide, avec un appel qui
n'aboutit pas, ou avec du code périmé. Les contrôles ci-dessous vérifient ce qui est **arrivé**.

```bash
# 1. L'application répond
curl -I https://telesoin.vinaitsolution.com                       # → HTTP/2 200

# 2. Le bandeau de développement a disparu
curl -s https://telesoin.vinaitsolution.com | grep -c "données affichées ne sont pas réelles"   # = 0

# 3. L'API répond, depuis le réseau interne uniquement
docker compose exec ui wget -qO- http://api:8080/actuator/health  # {"status":"UP"}

# 4. Les migrations ont passé
docker compose logs api | grep -iE "changeset|liquibase" | tail -5

# 5. Aucun service interne joignable de l'extérieur
nc -zv telesoin.vinaitsolution.com 5432 ; echo "attendu : échec"
nc -zv telesoin.vinaitsolution.com 8080 ; echo "attendu : échec"

# 6. Le média annonce la bonne adresse
docker compose logs media | grep -i "node-ip" | tail -2          # → l'IP publique, jamais 127.0.0.1
```

### 13.1 Le contrôle qui vaut tous les autres

L'affichage « Appel en cours » ne prouve rien : il apparaît dès que la signalisation aboutit,
c'est-à-dire **avant qu'un seul paquet média ait circulé**. La seule vérification valable est qu'une
piste soit reçue par l'autre navigateur.

```bash
# Depuis la machine de développement, contre la pile déployée
cd telesoin-ui
TELESOIN_BASE=https://telesoin.vinaitsolution.com \
  npx playwright test --project=pile-reelle e2e/pile-reelle/media-de-bout-en-bout.spec.ts
```

> Ce scénario ouvre deux navigateurs, établit un appel et **vérifie que chacun reçoit la piste de
> l'autre**. C'est exactement le défaut que les ports fermés produisent, et qu'aucun contrôle HTTP
> ne détecte.

### 13.2 La suite complète contre la pile déployée

Quarante-huit scénarios s'exécutent contre la pile réelle — PostgreSQL, serveur et relais
véritables. Ils éprouvent ce qu'aucun double d'essai ne peut refuser : le cloisonnement entre
établissements, les règles que seul le serveur porte, et les migrations telles qu'elles se sont
réellement appliquées.

```bash
cd telesoin-ui
TELESOIN_BASE=https://telesoin.vinaitsolution.com npx playwright test --project=pile-reelle
```

> Sans `TELESOIN_BASE`, la suite vise la pile locale (`http://localhost:4200`) : c'est le défaut,
> pour qu'elle se lance sans réglage.

> 🚨 **À faire sur la recette, non sur la production.** Ces scénarios **écrivent** : ils inscrivent
> des usagers, consignent des mesures, ouvrent des appels. Les lancer contre un environnement
> portant des dossiers réels y laisserait des données d'essai, mêlées à celles de vraies personnes
> et impossibles à distinguer ensuite.

> 📌 **Une pile déployée sans passage de cette suite n'est pas vérifiée, elle est seulement en
> ligne.**

---

## 14. Sauvegardes

> Sauvegardes chiffrées et immuables, restauration à un instant donné : [02-sauvegardes-immuables-et-tls.md](02-sauvegardes-immuables-et-tls.md).
> Le vidage ci-dessous reste une copie logique portable; il ne donne ni l'une ni l'autre.

**Sauvegarder la source de vérité ; reconstruire ce qui en dérive.**

| Élément | Sauvegardé ? | Pourquoi |
|---|---|---|
| Base PostgreSQL (`telesoin`) | ✅ | Source de vérité de tout le dossier |
| Volume `donnees-base` | ✅ *(via le vidage)* | Un vidage logique se restaure sur une version différente ; une copie de fichiers, non |
| Volume `donnees-cles` (coffre OpenBao) | ✅ **(§14.2)** | Sans lui, **rien** de ce qui est chiffré au repos — pièces jointes, sel des extractions — ne se relit, vidage de la base compris |
| Volume `donnees-documents` (MinIO) | ✅ **(§14.2)** | Les contenus des pièces jointes, déjà chiffrés : la base n'en garde que la description |
| Fichier d'initialisation du coffre (part de descellement) | ✅ **hors du serveur** | Le séquestre (§7.2) : sans lui, une copie du volume `donnees-cles` ne se descelle pas |
| Images construites | ❌ | Reconstruites, ou conservées sous leur étiquette (§6.2) |

```bash
cat > ~/telesoin/sauvegarder.sh << 'EOF'
#!/bin/bash
set -euo pipefail
DOSSIER=~/telesoin/sauvegardes
HORODATAGE=$(date +%Y%m%d-%H%M%S)
RETENTION_JOURS=30

docker exec telesoin-base-1 pg_dump -U telesoin telesoin \
  | gzip > "${DOSSIER}/telesoin-${HORODATAGE}.sql.gz"

# ── Une sauvegarde non vérifiée n'est pas une sauvegarde ──
# Un pg_dump interrompu produit un fichier gzip VALIDE mais tronqué. Le seul
# contrôle qui le détecte est la décompression complète.
gunzip -t "${DOSSIER}/telesoin-${HORODATAGE}.sql.gz"
TAILLE=$(stat -c%s "${DOSSIER}/telesoin-${HORODATAGE}.sql.gz")
[ "${TAILLE}" -gt 100000 ] || { echo "❌ Sauvegarde anormalement petite : ${TAILLE} octets"; exit 1; }

# ── Chiffrement au repos ──
# La sauvegarde contient des renseignements de santé, et elle quitte le disque du
# serveur. Une copie hors site en clair est une fuite qui attend.
if [ -n "${TELESOIN_CLE_SAUVEGARDE:-}" ]; then
  gpg --batch --yes --passphrase "$TELESOIN_CLE_SAUVEGARDE" \
      --symmetric --cipher-algo AES256 "${DOSSIER}/telesoin-${HORODATAGE}.sql.gz"
  rm -f "${DOSSIER}/telesoin-${HORODATAGE}.sql.gz"
fi

find "${DOSSIER}" -name "*.gz*" -mtime +${RETENTION_JOURS} -delete
echo "✅ Sauvegarde ${HORODATAGE}"
EOF
chmod +x ~/telesoin/sauvegarder.sh

# Quotidienne, à 3 h — la clef est lue depuis le fichier d'environnement
( crontab -l 2>/dev/null; echo "0 3 * * * set -a; . ~/telesoin/.env; set +a; ~/telesoin/sauvegarder.sh >> ~/telesoin/journaux/sauvegarde.log 2>&1" ) | crontab -
```

> 🚨 **Le guide CMS synchronise ses sauvegardes en clair vers un stockage objet. Ne pas reprendre ce
> geste ici** : ces vidages contiennent des renseignements de santé, et la copie hors site doit
> rester au Québec (§1.1) **et** chiffrée.

### 14.1 Restauration

```bash
cd ~/telesoin
docker compose stop ui api          # personne n'écrit pendant la restauration

# Déchiffrer si nécessaire
gpg --batch --passphrase "$TELESOIN_CLE_SAUVEGARDE" \
    --decrypt sauvegardes/telesoin-20260831-030000.sql.gz.gpg > /tmp/vidage.sql.gz

gunzip -c /tmp/vidage.sql.gz | docker exec -i telesoin-base-1 psql -U telesoin telesoin
rm -f /tmp/vidage.sql.gz

docker compose start api ui
docker compose logs api | grep -iE "changeset|liquibase" | tail -5
```

> 🔎 **Éprouver la restauration au moins une fois**, sur un environnement jetable. Une sauvegarde
> jamais restaurée est une hypothèse, pas une garantie — et l'[architecture de
> solution](../architecture-solution.md) engage une reprise en moins de quatre heures, ce qui ne se
> vérifie pas autrement.

### 14.2 Volumes `cles` et `documents`

Les deux volumes se sauvegardent **ensemble et au même instant que le vidage de la base** : une pièce jointe
décrite en base sans son contenu, ou chiffrée par une clé absente du coffre, est perdue. Copie à froid, pile arrêtée
quelques secondes — c'est la seule copie cohérente d'un stockage Raft et d'un MinIO sans outil propre :

```bash
cd ~/telesoin
COMPOSE="docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge"
HORODATAGE=$(date +%Y%m%d-%H%M%S)
./sauvegarder.sh                                   # vidage de la base (§14)
$COMPOSE stop api cles documents
for volume in donnees-cles donnees-documents; do
  docker run --rm -v "telesoin_${volume}:/v:ro" -v ~/telesoin/sauvegardes:/s alpine:3.20 \
    tar -C /v -czf "/s/${volume}-${HORODATAGE}.tar.gz" .
  gpg --batch --yes --passphrase "$TELESOIN_CLE_SAUVEGARDE" --symmetric --cipher-algo AES256 \
    ~/telesoin/sauvegardes/${volume}-${HORODATAGE}.tar.gz && rm -f ~/telesoin/sauvegardes/${volume}-${HORODATAGE}.tar.gz
done
$COMPOSE start cles documents api                 # le coffre se redescelle seul
```

Restauration : pile arrêtée, volume vidé puis rempli par `tar -xzf` (même commande, sens inverse), puis démarrage —
le coffre restauré se descelle avec la **même part** (celle du séquestre de l'initialisation qui l'a produit).

> ⚠️ **Effacement cryptographique** (destruction de fin de contrat, doc 22, étape 4) : la destruction d'une clé au
> coffre est immédiate et définitive, mais une copie **antérieure** de `donnees-cles` la contient encore. L'attestation
> inscrit la date de la dernière copie du coffre qui contient l'établissement et la durée de rétention des copies
> (30 jours ci-dessus) : les données ne sont illisibles partout qu'à l'échéance de cette dernière copie.

---

## 15. Mise à jour et retour arrière

```bash
cd ~/telesoin
COMPOSE="docker compose -f docker-compose.yml -f deploiement/ovh/docker-compose.production.yml --profile auto-heberge"
./sauvegarder.sh                                  # avant tout déploiement — et les volumes cles/documents (§14.2)
docker load < telesoin-api.tar.gz                 # ou « $COMPOSE build » (voie A)
$COMPOSE up -d --remove-orphans
$COMPOSE ps

# Les migrations Liquibase s'appliquent au démarrage de l'API
docker compose logs api | grep -iE "changeset|liquibase" | tail -5
```

> 🚨 **Le retour arrière ne passe pas par la seule image précédente.** Les changements de schéma
> vont dans un sens : une image applicative plus ancienne que la base démarre, mais une base plus
> ancienne que l'image échoue au premier accès. Revenir en arrière suppose donc de **restaurer le
> vidage pris avant la mise à jour** (§14.1), puis de redémarrer l'image précédente.

```bash
docker images telesoin-api --format '{{.Tag}}\t{{.CreatedSince}}'   # ce qui reste disponible
```

> 📌 **Si la seule étiquette est `latest`, il n'y a pas de retour arrière possible** — la version qui
> vient de poser problème porte ce nom, et la précédente n'en a plus aucun. C'est la seule raison
> d'étiqueter par date ou par empreinte (§6.2), et elle ne se manifeste que le jour où l'on en a
> besoin, ce qui est précisément le mauvais moment pour la découvrir.

> 🔐 **Le retour arrière ne touche jamais au coffre de clés.** On ne revient pas à une version sans coffre une fois
> des données chiffrées par lui : elles deviendraient illisibles. Les volumes `donnees-cles` et `donnees-documents`
> restent en place; seule l'image de l'API (et la base, §14.1) reviennent en arrière. Ne **jamais** lancer
> `down -v` sur ce serveur : il efface aussi le coffre.

### 15.0 Par la chaîne de livraison (ADR-0162)

La mise à jour décrite ci-dessus est désormais faite par la chaîne, palier par palier (dev, preprod, prod — ce serveur
étant le palier « prod » de démonstration), après approbation humaine : SSH à empreinte d'hôte épinglée, images tirées
par **empreinte** (surcharge `deploiement/ovh/docker-compose.livraison.yml`, fichier `.env.livraison`), `pg_dump`
avant, `up -d --no-build` (jamais `down`, jamais `-v`), santé, `nginx -t` puis rechargement de `vina_nginx`, essai de
fumée, **retour arrière automatique** aux images précédentes. Un palier neuf se prépare une fois, sur le serveur, par
`deploiement/ovh/preparer-le-palier.sh` (secrets tirés sur place). Voir
[`05-pipeline-par-paliers.md`](05-pipeline-par-paliers.md) § 6 et [`06-devsecops-ci-cd.md`](06-devsecops-ci-cd.md).

### 15.1 Répéter le déploiement avant de le faire

Le 2026-11-27, `develop` a été déployé sans que la composition du serveur ait jamais démarré ailleurs : l'API a
refusé de démarrer faute de coffre de clés. **Toute mise à jour est désormais répétée d'abord**, sur un poste de
développement, avec la composition exacte du serveur :

```bash
cd telesoin                       # depuis la copie de travail, sur la branche à déployer
deploiement/repeter-ovh.sh        # 10 à 25 min; « RÉPÉTITION DU DÉPLOIEMENT OVH RÉUSSIE » ou l'étape en échec
```

Le script démarre `docker-compose.yml` + `deploiement/ovh/docker-compose.production.yml`, profil `auto-heberge`,
`SPRING_PROFILES_ACTIVE=prod`, `TELESOIN_CONTEXTES_BD=production,demo`, sous un projet à part
(`telesoin-repetition-ovh`, ports 14300…) et avec un `.env` d'essai généré, puis vérifie : initialisation unique du
coffre (et refus d'une seconde), API saine, `/connexion` servie, dépôt d'une pièce jointe — qui crée la clé de
l'établissement au coffre — et sa relecture à l'identique, contenu chiffré au repos, **arrêt complet et
redémarrage**, relecture de la même pièce. Il retire ensuite ses conteneurs et **ses** volumes
(`TELESOIN_REPETITION_GARDER=1` pour les garder).

> 📌 **Une mise à jour qui n'a pas passé la répétition ne se déploie pas.**

### 15.2 Passage au coffre et à l'entrepôt auto-hébergés (incident du 2026-11-27)

Serveur en place sous la version 2.0 de ce guide (surcharge écrite à la main, aucun coffre) :

1. Sur le poste : `deploiement/repeter-ovh.sh` sur la branche à déployer — réussie.
2. Sur le serveur : `./sauvegarder.sh` (§14), et vérifier le vidage.
3. Porter le code (§6) : `deploiement/`, `outils/cles/`, `outils/sauvegarde/` et `docker-compose.yml` compris.
4. Ajouter au `.env` les six variables du bloc « Coffre de clés et entrepôt des documents » (§7), valeurs tirées par
   `openssl rand -hex`.
5. Retirer l'ancienne surcharge : `mv docker-compose.production.yml docker-compose.production.yml.ancien`.
6. Construire : `$COMPOSE build` (l'outillage porte le nouveau script de préparation des documents; l'API, les
   nouveaux adaptateurs).
7. Arrêter la pile **entière** : `$COMPOSE down` (sans `-v`). Le certificat d'essai est reproduit pour couvrir
   `cles` et `documents` : la base doit redémarrer pour relire le sien, sinon l'API refuse sa connexion TLS.
8. Initialiser le coffre (§7.2, étapes 1 et 2), ajouter `TELESOIN_CLES_PART_DE_DESCELLEMENT` au `.env`, ranger le
   séquestre hors du serveur.
9. Démarrer : `$COMPOSE up -d`; `$COMPOSE ps` — `cles`, `api`, `ui` « healthy ». Contrôles du §13.
10. Première sauvegarde des volumes `cles` et `documents` (§14.2).

Retour arrière tant qu'aucune pièce jointe n'a été déposée : `$COMPOSE down`, restaurer l'ancienne surcharge et
l'image précédente (§15); les volumes `donnees-cles` et `donnees-documents`, encore vides, peuvent rester. Après le
premier dépôt : retour arrière de l'image seulement, coffre et entrepôt gardés (ci-dessus).

---

## 16. Supervision

```bash
cat > ~/telesoin/sante.sh << 'EOF'
#!/bin/bash
set -uo pipefail
ECHECS=0

etat() { docker inspect --format '{{.State.Health.Status}}' "$1" 2>/dev/null || echo absent; }

for conteneur in telesoin-ui-1 telesoin-api-1 telesoin-base-1; do
  ETAT=$(etat "$conteneur")
  if [ "$ETAT" = "healthy" ]; then echo "✅ $conteneur"
  else echo "❌ $conteneur : $ETAT"; ECHECS=$((ECHECS+1)); fi
done

# Le média n'a pas de sonde : on vérifie qu'il écoute, et surtout CE QU'IL ANNONCE.
# Un LiveKit parfaitement sain qui annonce 127.0.0.1 laisse tous les appels muets
# sans qu'aucun conteneur ne paraisse en défaut.
ANNONCE=$(docker logs telesoin-media-1 2>&1 | grep -io "node-ip[= ][0-9.]*" | tail -1)
case "$ANNONCE" in
  *127.0.0.1*|"") echo "❌ média : adresse annoncée absente ou de bouclage (${ANNONCE:-aucune})"; ECHECS=$((ECHECS+1)) ;;
  *)              echo "✅ média : ${ANNONCE}" ;;
esac

df -h / | tail -1
free -h | head -2
exit $ECHECS
EOF
chmod +x ~/telesoin/sante.sh
( crontab -l 2>/dev/null; echo "*/5 * * * * ~/telesoin/sante.sh >> ~/telesoin/journaux/sante.log 2>&1" ) | crontab -
```

> 🔎 **Le contrôle de l'adresse annoncée n'est pas décoratif.** L'état « healthy » des trois autres
> conteneurs est parfaitement compatible avec une plateforme dont **aucun appel n'aboutit**. C'est
> le genre de panne qu'on découvre par un appel d'infirmière, faute d'avoir mesuré ce qui compte.

---

## 17. Ce que la donnée de santé impose en plus

Ces points n'existent pas dans le déploiement du CMS. Ils ne sont pas facultatifs.

| Exigence | Ce qu'il faut faire |
|---|---|
| **Hébergement au Québec** | Localisation **Beauharnois (BHS)**, sauvegardes comprises (§1.1). C'est un engagement écrit du document 6 de la réponse. |
| **Sauvegardes chiffrées** | §14. Jamais de copie hors site en clair, jamais hors du Québec. |
| **Journalisation des accès** | Déjà assurée par l'application (`@Journalise`). Conserver les journaux **applicatifs**, non seulement ceux de nginx — l'architecture engage ≥ 180 jours en ligne. |
| **Aide à l'interprétation distante** | `ANTHROPIC_API_KEY` renseignée = les données sortent du parc. Sans évaluation des facteurs relatifs à la vie privée, **laisser la variable vide** : le rédacteur local suffit et ne transmet rien. |
| **Second facteur** | Livré et éprouvé. À **exiger** pour tout compte accédant à des renseignements de santé — chacun inscrit le sien depuis *Mon compte*. |
| **Aucun appel enregistré** | Rien à configurer : il n'existe aucune colonne d'enregistrement dans le schéma, et le jeton émis par l'API n'accorde jamais l'autorisation correspondante. L'absence se vérifie plutôt qu'elle ne se règle. |

---

## 18. Ce que ce déploiement ne fournit pas

Écarts avec les engagements de l'[architecture de solution](../architecture-solution.md) et du
[document 6 de la réponse](../reponse-avis/06-securite-renseignements.md). Chacun est **assumé**,
pas oublié.

| Engagement | Sur un VPS unique | Conséquence |
|---|---|---|
| Disponibilité 99,5 % en heures de suivi clinique | Non tenue | **Un seul serveur = un seul point de défaillance.** Un redémarrage OVH est une interruption |
| Reprise (RTO) ≤ 4 h | Non tenue | La reprise dépend d'une restauration manuelle et de la disponibilité d'une machine de remplacement |
| Perte de données (RPO) ≤ 15 min sur mesures et alertes | Non tenue | Sauvegarde **quotidienne** : perte possible jusqu'à 24 h (§14) |
| Capacité 400 usagers actifs, marge ×5 | Non éprouvée | Aucun test de charge n'a été passé sur cette machine |
| Environnements production / formation / hors production séparés | Absents | Une seule pile, un seul jeu de données |
| Rétention des journaux ≥ 180 jours | Partielle | Rotation à 5 × 10 Mio par service (§9.3) : quelques semaines, non six mois |
| Fédération OpenID Connect raccordée | Adaptateur livré, **non vérifié** | Voir AD-65 : jamais éprouvé contre un fournisseur réel |
| Chiffrement des sauvegardes hors site géré | Manuel (GPG, §14) | Rotation de clef manuelle, sans traçabilité |
| Secrets gérés (rotation, audit) | Fichier `.env` en `chmod 600` | Rotation manuelle, sans traçabilité |
| Coffre de clés sous module matériel, descellé à plusieurs | OpenBao descellé par une part unique en variable (§7.2) | Qui lit le `.env` **et** le volume `donnees-cles` déchiffre tout |
| Protection anti-déni de service | Absente | Un Cloudflare gratuit devant le VPS comble en partie l'écart |

> 📌 **Ce tableau est le cœur du document.** Un déploiement sur VPS est parfaitement légitime pour
> une démonstration ou un pilote ; le présenter comme l'hébergement proposé ne le serait pas.

---

## 19. Aide-mémoire des pannes propres à ce produit

| Symptôme | Cause la plus fréquente |
|---|---|
| « Appel en cours » des deux côtés, aucune image | UDP 30300 fermé au pare-feu OVH, ou `TELESOIN_MEDIA_IP` resté à `127.0.0.1` (§4.4) |
| Appel fonctionnel au bureau, jamais au domicile | TCP 7981 fermé — le repli manque là où l'UDP est bloqué (§4.1) |
| L'appel s'ouvre puis se ferme après une minute | `proxy_read_timeout` par défaut sur `/media/` (§10.4) |
| `nginx: [emerg] host not found in upstream` | Dans l'ordre : (1) le conteneur nommé **ne tourne pas** — un réseau vide résout aussi peu qu'un réseau absent ; (2) `vina_nginx` n'est pas sur le réseau de la pile (§10.1) ; (3) un `proxy_pass` porte encore un nom littéral au lieu d'une variable (§10.3). `docker exec vina_nginx getent hosts <nom>` distingue les trois en une commande |
| TÉLÉSOIN rend 502, les autres sites fonctionnent | nginx démarre grâce à la variable, mais n'est toujours pas sur le réseau de la pile (§10.1) |
| Le bandeau « données non réelles » subsiste | `TELESOIN_ENVIRONNEMENT` ≠ `production` |
| L'interface charge, aucune donnée | Origine absente de `TELESOIN_ORIGINES_APPLICATION` |
| L'API ne démarre pas, journaux Liquibase | Migration en échec : restaurer le vidage avant de réessayer (§14.1) |
| Construction tuée, code de sortie 137 | Mémoire insuffisante à la compilation : swap absent (§6.1) |
| `telesoin-media-1` en `Restarting (0)`, journaux « is a directory » | `media/livekit.yaml` absent au premier `up` : Docker a créé un répertoire à sa place. Le retirer, transférer le fichier, redémarrer (§6.1) |
| Les autres piles du serveur ralentissent | `mem_limit` absente sur l'API : la JVM se sert sur l'hôte (§2.2) |
| `required variable … is missing a value` | `.env` absent ou incomplet — y compris pour un simple `build` (§7) |
| API arrêtée : « Démarrage refusé : le fournisseur de clés … exige telesoin.cles… » | Variable du coffre ou de l'entrepôt absente, ou surcharge OVH non employée (§7.2, §8) |
| `api` en attente, `cles` « unhealthy » | Coffre scellé : `TELESOIN_CLES_PART_DE_DESCELLEMENT` absente ou erronée, ou coffre jamais initialisé (§7.2). `$COMPOSE logs cles` le dit |
| API arrêtée : « seau des documents … versionné » ou « introuvable ou refusé » | `documents-preparation` en échec, ou seau modifié à la main (§7.2) |
| API : « Connexion AppRole refusée par le coffre de clés » | `role_id` ou `secret_id` du `.env` différents de ceux inscrits à l'initialisation |

---

## 20. Liste de contrôle

### Avant le déploiement

- [ ] VPS commandé **en région Beauharnois (BHS)** — jamais Gravelines ni Strasbourg (§1.1)
- [ ] Offre dimensionnée : Comfort 8 Go pour la plateforme seule, Elite 16 Go en co-hébergement (§3)
- [ ] DNS : `telesoin` pointe vers l'IP du VPS (`dig` vérifié) (§4.3)
- [ ] Pare-feu OVH Edge Network : 22 / 80 / 443 **+ 30300 UDP + 7981 TCP**, refus en priorité 19 (§4.2)
- [ ] Préparation du serveur faite (§1 à 3 du guide CMS), swap vérifié par `swapon --show`
- [ ] Ports libres constatés sur la machine : 4300, 7982, 7981, 30300 (§12.1)

### Déploiement

- [ ] **Répétition du déploiement réussie** sur le poste, pour la branche déployée (§15.1)
- [ ] `.env` créé **sur le serveur**, `chmod 600`, aucun `REMPLACER` restant, jamais transféré depuis le poste (§7)
- [ ] Coffre de clés initialisé **une fois**, séquestre rangé hors du serveur puis effacé du serveur (§7.2)
- [ ] `docker compose config` passe — tous les secrets obligatoires sont renseignés (§7)
- [ ] `TELESOIN_MEDIA_IP` = **IP publique**, jamais `127.0.0.1` (§4.4)
- [ ] `TELESOIN_ENVIRONNEMENT=production`
- [ ] **`mem_limit` posée sur chaque service** — sans elle, la JVM se dimensionne sur l'hôte (§2.2, §8)
- [ ] Rotation des journaux Docker en place (§9.3)
- [ ] `docker compose ps` : `base`, `api` et `ui` en **healthy** — donc migrations Liquibase appliquées (§9)
- [ ] **Aucun port publié pour `base` et `api`** (§9.1)
- [ ] `vina_nginx` raccordé au réseau **`telesoin_partage`** — jamais à `telesoin_interne`, qui porte l'API et la base (§10.1)
- [ ] Liaison déclarée dans le `compose.yml` du CMS, pour survivre à une recréation du conteneur (§10.2)
- [ ] Amont nginx déclarés **par variable** avec `resolver` — un TÉLÉSOIN arrêté ne doit pas empêcher nginx de démarrer (§10.3)
- [ ] `nginx -t` avant chaque `reload` (§10.4)
- [ ] Nom d'hôte de TÉLÉSOIN tranché — `telesoin` ou `sante`, pas les deux (§11)
- [ ] `telesoin.vinaitsolution.com` ajouté au `server_name` du bloc HTTP `:80` **avant** certbot (§10.5)
- [ ] Liste des domaines relue par `certbot certificates`, **non recopiée du guide** (§11)
- [ ] Certificat étendu avec `--expand` **en listant tous les domaines déjà couverts** (§11)
- [ ] nginx rechargé **après** l'émission — sinon il sert encore l'ancien certificat (§11)

### Après le déploiement

- [ ] `curl -I https://telesoin.vinaitsolution.com` → HTTP/2 200 (§13)
- [ ] Bandeau « données non réelles » absent (§13, contrôle n° 2)
- [ ] Ports 5432 et 8080 **injoignables depuis l'extérieur** (§13, contrôle n° 5)
- [ ] Le média annonce l'**IP publique**, jamais `127.0.0.1` (§13, contrôle n° 6)
- [ ] **Appel vidéo éprouvé de bout en bout**, piste reçue des deux côtés — non seulement « Appel en cours » (§13.1)
- [ ] Suite `pile-reelle` passée **contre l'adresse déployée**, sur une recette et non sur la production (§13.2)
- [ ] Sauvegarde quotidienne **chiffrée** en place, **et une restauration éprouvée au moins une fois** (§14, §14.1)
- [ ] Volumes `donnees-cles` et `donnees-documents` sauvegardés avec la base, au même instant (§14.2)
- [ ] Contrôle de santé en place, **avec la vérification de l'adresse annoncée par le média** (§16)
- [ ] `ANTHROPIC_API_KEY` vide, ou évaluation des facteurs relatifs à la vie privée faite (§17)
- [ ] Écarts avec les engagements (§18) **communiqués** à qui reçoit la démonstration

---

*Document d'exploitation — VINA TÉLÉSOIN, télésurveillance et soins virtuels à domicile.
L'hébergement proposé à l'Établissement reste celui décrit au
[document 6 de la réponse](../reponse-avis/06-securite-renseignements.md) : logiciel-service
infonuagique sur OVHcloud Beauharnois, avec environnements séparés.*
