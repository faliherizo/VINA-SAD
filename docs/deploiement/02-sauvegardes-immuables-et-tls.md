# Sauvegardes immuables, restauration et terminaison TLS

*Chapitre d'exploitation. Public : personne chargée d'exploiter la plateforme — sauvegarder, restaurer, éprouver
la reprise, exposer l'application en HTTPS.*

| | |
|---|---|
| **Date** | 2026-11-24 |
| **Décision** | [ADR-0107](../XX977349-261102/analyse/05_gouvernance/adr/ADR-0107-sauvegardes-immuables-restauration-eprouvee-et-tls.md) — US-459 |
| **Exigences** | Devis 13.7, 17.2, 17.3, 17.4 (sauvegarde, restauration, RPO 1 h, RTO 4 h) · 16.9, 23.10 (TLS) |
| **Outils** | `telesoin/outils/sauvegarde/` · `telesoin/outils/tls/` · profils `sauvegarde` et `tls` de `telesoin/docker-compose.yml` |
| **Essais** | `SauvegardesImmuablesEtRestaurationTest`, `RelaisTlsTest` (module `telesoin-bootstrap`, `mvn verify`) |

> **Ce qui est éprouvé, et où.** Tout ce chapitre est exécuté par les essais ci-dessus, en bac à sable : MinIO tient
> lieu du stockage objet de l'hébergeur, un certificat d'essai tient lieu du certificat public.
> **Hébergeur de production désigné le 2026-11-26 : Microsoft Azure (ADR-0133).** Azure Blob ne parle pas l'API S3 et
> Flexible Server n'admet pas d'`archive_command` : en production, la base est sauvegardée par le service géré avec
> une copie immuable indépendante, et ce chapitre devient le **repli** (pgBackRest en dépôt `azure` vers un conteneur
> Blob à immuabilité verrouillée) si cette copie ne tient pas le RPO de 1 h. Il reste la référence des essais de
> restauration (vérification table par table) et de la terminaison TLS.
> Le vidage `pg_dump` du guide OVH (`01-ovh-vps.md` §14) reste utile comme copie logique portable d'une version de
> PostgreSQL à l'autre; il ne donne ni restauration à un instant donné ni immuabilité.

---

## 1. Principe

| Élément | Mécanisme | Ce qu'il garantit |
|---|---|---|
| Journaux de transactions (WAL) | `archive_command` → `pgbackrest archive-push`, segment fermé au plus tard toutes les `TELESOIN_SAUVEGARDE_DELAI_ARCHIVAGE` s (60) | Perte de données bornée par ce délai, même si le serveur disparaît |
| Sauvegarde complète | `sauvegarder.sh full`, quotidienne (`sauvegarde-planifiee`) | Point de départ de toute restauration; borne la durée de rejeu |
| Chiffrement | pgBackRest `aes-256-cbc`, phrase hors du coffre | Aucune donnée de santé lisible au coffre; la base refuse d'archiver sans phrase |
| Coffre | S3 à **verrou d'objet, mode COMPLIANCE**, `TELESOIN_COFFRE_VERROU_JOURS` (35) | Aucune version supprimée ni modifiée avant l'échéance — pas même par le compte racine |
| Comptes | racine (préparation seulement) ≠ compte de sauvegarde (lire, déposer, lister) | La base, si elle est compromise, ne détient pas la clé du coffre |
| Restauration | `TELESOIN_RESTAURATION=derniere` ou `=<horodatage>` sur une base vierge | Reprise après perte du serveur, ou retour avant une corruption logique (PITR) |

## 2. Mettre en place (bac à sable ou serveur d'essai)

Dans `telesoin/.env` (modèle : `.env.exemple`, section « Sauvegardes immuables ») :

```bash
TELESOIN_SAUVEGARDE_ARCHIVAGE=actif
TELESOIN_SAUVEGARDE_CHIFFREMENT=$(openssl rand -base64 48)    # à mettre AUSSI sous séquestre, hors du coffre
TELESOIN_COFFRE_RACINE_CLE=…            TELESOIN_COFFRE_RACINE_SECRET=…
TELESOIN_COFFRE_SAUVEGARDE_CLE=…        TELESOIN_COFFRE_SAUVEGARDE_SECRET=…
TELESOIN_COFFRE_VERROU_JOURS=35         TELESOIN_SAUVEGARDE_RETENTION_JOURS=35
```

```bash
cd telesoin
docker compose --profile sauvegarde up -d --build
docker compose logs coffre-preparation          # → « Coffre prêt : … verrou COMPLIANCE 35 j »
docker compose logs sauvegarde-planifiee        # → « full backup: AAAAMMJJ-HHMMSSF », « status: ok »
```

> 🚨 **La phrase de chiffrement perdue, aucune sauvegarde ne se restaure.** Elle se conserve hors du coffre et hors
> du serveur (séquestre de l'organisme ou coffre de clés de l'hébergeur), au même titre que les clés des pièces
> jointes (E-12).

> 🚨 **Le verrou COMPLIANCE ne se lève pas.** Un seau créé avec 3 650 jours garde chaque version dix ans, sans
> recours. Choisir la durée avec la politique de conservation (Devis 17.4) et la destruction (22.4, §6).

## 3. Sauvegarder à la demande

```bash
docker compose exec base sauvegarder.sh            # complète
docker compose exec base sauvegarder.sh diff       # différentielle depuis la dernière complète
docker compose exec -u postgres base pgbackrest info
```

`sauvegarder.sh` vérifie d'abord (`pgbackrest check`) qu'un journal part réellement au coffre : une sauvegarde sans
ses journaux ne se restaure pas.

## 4. Restaurer

Toujours dans une **base vierge** — un autre volume, une autre machine —, jamais par-dessus la base en service.

```bash
# Perte du serveur : la dernière sauvegarde, puis tous les journaux archivés
docker compose run --rm --no-deps -e TELESOIN_RESTAURATION=derniere -e TELESOIN_SAUVEGARDE_ARCHIVAGE=inactif \
    -v telesoin-restauree:/var/lib/postgresql/data -v telesoin-restauree-connecteur:/var/run/postgresql base

# Corruption logique : s'arrêter juste avant l'erreur (heure UTC de la base)
docker compose run --rm --no-deps -e "TELESOIN_RESTAURATION=2026-11-24 10:15:00+00" \
    -e TELESOIN_SAUVEGARDE_ARCHIVAGE=inactif \
    -v telesoin-restauree:/var/lib/postgresql/data -v telesoin-restauree-connecteur:/var/run/postgresql base
```

Les deux `-v` remplacent les volumes du service : la restauration n'écrit ni dans les données de la base en
service, ni dans son connecteur local (deux serveurs sur le même connecteur se le disputeraient).

La base restaurée démarre en promotion : elle accepte les écritures. On y vérifie le contenu, puis on y raccorde
l'API (ou on échange les volumes), et l'on remet `TELESOIN_SAUVEGARDE_ARCHIVAGE=actif` — la nouvelle ligne de temps
s'archive à la suite de l'ancienne, sans l'écraser. Une base de production restaurée hors production est refusée
par l'API (empreinte d'environnement, ADR-0086) : c'est voulu.

## 5. Éprouver — à chaque exercice (trimestriel, `08 §8.4`)

| Preuve | Commande | Résultat attendu |
|---|---|---|
| Restauration complète et PITR, intégrité table par table, RPO/RTO mesurés | `mvn verify -Dtest=SauvegardesImmuablesEtRestaurationTest` | Empreintes identiques à T1; lignes `MESURE` au rapport |
| Immuabilité du coffre réel | `docker compose run --rm coffre-preparation eprouver-l-immuabilite.sh` | `PREUVE 1` à `PREUVE 6 réussie`, code 0 |

`eprouver-l-immuabilite.sh` agit avec le **compte racine** sur un fichier de la dernière sauvegarde complète :
verrou COMPLIANCE à échéance future, contenu chiffré, suppression refusée (même avec contournement), levée du verrou
et passage en gouvernance refusés, écrasement qui n'ajoute qu'une version (l'originale, intacte au SHA-256 près,
est remise en version courante), suppression du seau refusée. Chaque refus doit venir du verrou (« WORM
protected »), non d'une erreur de syntaxe. Le journal de l'exercice se conserve comme preuve (Devis 13.7, OAT 13.14).

## 6. Rétention et destruction

- `TELESOIN_SAUVEGARDE_RETENTION_JOURS` expire les sauvegardes **pour pgBackRest**; le coffre en garde chaque
  version jusqu'à l'échéance du verrou. La rétention ne dépasse jamais le verrou.
- Une donnée détruite par la plateforme (FONC-S06, Devis 22.4) **survit dans les sauvegardes jusqu'à l'échéance de
  leur verrou** : c'est le prix de l'immuabilité. L'attestation de destruction doit l'énoncer (« effacée des bases
  actives le …; des sauvegardes au plus tard le … + `TELESOIN_COFFRE_VERROU_JOURS` jours »). La purge des versions
  échues relève d'une règle de cycle de vie du coffre, à poser chez l'hébergeur.

## 7. Terminaison TLS

```bash
docker compose --profile tls up -d     # https://localhost:4443 — HTTP 4280 redirigé
```

Le relais (`outils/tls/relais-tls.conf.template`, nginx non privilégié) se place devant l'interface, qui relaie
`/api` et `/ws` :

- **TLS 1.2 et 1.3 seulement**; en 1.2, suites ECDHE + AES-GCM ou ChaCha20-Poly1305 uniquement (profil Mozilla
  « intermediate »); tickets de session désactivés;
- **HSTS** `max-age=63072000; includeSubDomains` sur toute réponse; HTTP ne sert qu'une **redirection 301** vers
  l'hôte public **configuré** (`TELESOIN_TLS_HOTE_PUBLIC`), jamais vers l'hôte annoncé par le client;
- **en-têtes de provenance écrasés** (`X-Forwarded-For/Proto/Host/Port`) et **en-têtes de certificat client
  effacés** (`X-Client-Cert`, `X-SSL-Client-*`, `X-Forwarded-Client-Cert`, `SSL-Client-Cert`) : l'en-tête
  `X-Client-Cert` ne porte que ce que le relais a lui-même vérifié (condition de déploiement de la liaison au
  certificat, ADR-0096, branche `lot-oauth`);
- **agrafage OCSP** actif dès que le certificat désigne un répondeur; ignoré pour un certificat d'essai (nginx
  l'écrit au démarrage) ou d'une autorité qui ne publie plus que des listes de révocation.

Le relais sert aussi **`/rtc`** — signalisation du serveur média — sur le même 443, vers le relais TLS du serveur
média (`TELESOIN_TLS_MEDIA_AMONT`, certificat vérifié contre `/certificats/ca.crt`); les liens internes en TLS
(antivirus, serveur média, courtier temps réel) sont décrits au chapitre
[`03-temps-reel-multi-instance-et-liens-internes-tls.md`](03-temps-reel-multi-instance-et-liens-internes-tls.md)
(ADR-0131).

En production, le certificat (`public.crt`, `private.key` dans le volume `/certificats`) vient de l'hébergeur ou
d'une autorité publique; le guide OVH (`01-ovh-vps.md`) décrit l'équivalent sur un nginx d'hôte avec certbot.

Vérifier de l'extérieur :

```bash
openssl s_client -connect telesoin.example.ca:443 -tls1_1 </dev/null    # → « alert protocol version »
openssl s_client -connect telesoin.example.ca:443 -tls1_3 -brief </dev/null
curl -sI https://telesoin.example.ca/ | grep -i strict-transport-security
```

## 8. Horodatage

Les conteneurs n'ont pas d'horloge propre : ils lisent celle du noyau de l'hôte. Les heures de la base — et donc
la cible d'une restauration à un instant donné, l'ordre du journal d'utilisation et ses empreintes — valent ce que
vaut l'horloge de l'hôte. La synchronisation NTP des hôtes (chrony ou service de l'hébergeur) et la supervision de
leur dérive sont donc une exigence d'hébergement (E-10, Devis 16.14), non un réglage de l'application.
