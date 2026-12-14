# 09 — Exécution de la vague 3, sous-vagues 3a et 3b (2026-12-14)

Services partagés de la plateforme : courtier Kafka, absences, notification (3a), audit (3b). Les sous-vagues 3c
(document, avec clamd et Azurite) et 3d (integration et patient) restent **différées** (03 § 3, ADR-0241), comme les
bancs de la vague 6.

## 1. Images

Les dépôts `vhp-absences`, `vhp-notification` et `vhp-audit` ne sont pas sous git : pas de SHA de commit à
consigner. Comme en vague 1 (07 § « Révision des sources »), l'étiquette est l'empreinte des artefacts : les 12 premiers
caractères du SHA-256 de (SHA-256 du jar `*-api-*-exec.jar`, puis SHA-256 de l'arborescence `*-migration/target/migration`).
Jars du 2026-12-07, aucune source plus récente; rapports surefire et failsafe : 73, 99 et 50 essais, 0 échec, 0 erreur.

| Service | Étiquette | SHA-256 du jar (début) | SHA-256 de la migration (début) |
|---|---|---|---|
| absences | `519a71dc255c` | `f33410e23bc13c7d…` | `6fae6e15cf989d02…` |
| notification | `d24305824ef8` | `04255bdc556d18e6…` | `e5c436b72f35293a…` |
| audit | `730a4cc13137` | `595ccde0477d05ed…` | `cf95b2fbb43570c8…` |

Construites en `linux/amd64`, expédiées par `docker save | gzip | ssh 'gunzip | docker load'`. Images tierces épinglées
dans `~/vhp/.env` : `apache/kafka@sha256:0bc1bb24…5d40` (4.1.1), `axllent/mailpit@sha256:81370195…350f1a` (v1.21.8,
déjà sur l'hôte). Les variables des services différés reçoivent la valeur explicite `non-deploye` : Compose exige une
valeur pour interpoler tout le fichier, et ces services ne sont jamais démarrés.

Sauvegarde préalable : `~/sauvegardes/vhp-avant-vague-3-20261214-0827` (`.env`, compositions des vagues 2 et 3).

## 2. Écart trouvé et corrigé pendant la vague

**notification-api redémarrait en boucle** (24 redémarrages) : `vhp.notification.poussee.url doit être en HTTPS hors
boucle locale` (`ProprietesNotification`). La composition lui donnait `http://vhp-poussee:8080`, adresse du banc
`vina-poussee` de la vague 6, différée. Sans ce réglage, le canal de poussée n'a pas d'expéditeur et n'est jamais
retenu (`@ConditionalOnProperty`) : la variable est retirée de `docker-compose.vague-3.yml`, avec la consigne que la
vague 6 l'ajoute en `https://`.

## 3. Contrôles

- `*-migration` : `Exited (0)` (plateforme, absences, notification, audit).
- `vhp-kafka`, `vhp-courriel`, `vhp-absences-api`, `vhp-notification-api`, `vhp-audit-api`, `vhp-plateforme-api`
  (recréée avec ses événements) : `healthy`, 0 redémarrage après la correction.
- Kafka : le sujet `vhp-plateforme` existe.
- Portail : `https://cisss-demo.demo.sante.vinaitsolution.com/bff/api/v1/{notifications,absences,audit}` répondent
  **401** sans session (502 avant la vague) : le relais atteint les services.

## 4. Mesures (`free -m`)

| Moment | Disponible (Mio) |
|---|---:|
| Avant la vague (Télésoin à jour, US-644 livrée) | 2 727 |
| Après 3a | 2 598 |
| Après 3b | 2 482 |

Seuil de passage d'une sous-vague à la suivante : 1 200 Mio disponibles. Les sous-vagues 3c (≈ 1 160) et 3d (≈ 740)
ne tiennent pas ensemble sous ce seuil : elles restent différées, comme prévu.

## 5. Retour arrière (non exécuté : la vague est verte)

`$C stop audit-api`, puis `$C stop notification-api absences-api courriel kafka`; plateforme-api sans événements :
`$C` réduit à `-f vague-1 -f vague-2`, puis `up -d plateforme-api`. Restaurer `~/vhp/.env` depuis la sauvegarde.
