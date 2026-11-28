# 11. Fiche réseau et déclaration de sécurité des postes (Devis 23.10, 23.5)

> Établie le 2026-11-20 (lot TI 17, ADR-0048) à partir de la configuration versionnée :
> `telesoin/docker-compose.yml`, `docker-compose.relais.yml`, `media/livekit.yaml`,
> `telesoin-ui/nginx.conf`, `telesoin-ui/point-entree.sh`, `telesoin-api/.../application.yml`,
> `telesoin-ui/src/app/partage/service-temps-reel.ts`, `service-appels.ts`, et le guide de
> déploiement de référence [`docs/deploiement/01-ovh-vps.md`](../../../deploiement/01-ovh-vps.md).
> **Rien n'y figure que le code ou la configuration n'exige.** Ce qui dépend de l'hébergement réel
> est marqué 🏗️; ce qui dépend de l'organisme est marqué 🏛️.

## 1. Principe

Tous les flux sont **initiés par le poste**, vers la plateforme hébergée; aucun flux entrant vers le
réseau de l'organisme. Avec le relais TURN déployé (ADR-0048), **le seul port sortant requis est
443/TCP en TLS** : les ports média directs deviennent une optimisation (latence), non une condition.

## 2. Domaines et adresses à autoriser

| Destination | Sert à | Origine dans la configuration | Statut |
|---|---|---|---|
| Domaine de l'application (ex. de référence : `telesoin.vinaitsolution.com`) | Pages, `/api/*`, `/ws/telesoin`, `/assets/configuration.json`; signalisation média `/media` dans le déploiement de référence | `nginx.conf`, `TELESOIN_ORIGINES_APPLICATION`, `TELESOIN_MEDIA_ADRESSE` | 🏗️ nom définitif à fixer avec l'hébergement |
| Adresse du serveur média, si sa signalisation n'est pas relayée sous le domaine de l'application | WebSocket de signalisation LiveKit | `TELESOIN_MEDIA_ADRESSE`, `TELESOIN_MEDIA_ORIGINE` (inscrite dans `connect-src`) | 🏗️ le déploiement de référence la relaie sous `/media` : rien de plus à autoriser |
| Adresse IP publique du serveur média (`TELESOIN_MEDIA_IP`) | Flux média directs (facultatifs avec le relais) | `--node-ip` de LiveKit | 🏗️ |
| Domaine du relais TURN (`TELESOIN_RELAIS_DOMAINE`) | Flux média relayés en TLS | `TELESOIN_RELAIS_ADRESSES` | 🏗️ |
| Fournisseur d'identités de l'établissement (ex. `login.microsoftonline.com` pour Entra ID) | Connexion institutionnelle OIDC (redirection du navigateur) | Fournisseur saisi par établissement (ADR-0025) | 🏛️ déjà autorisé par l'organisme pour ses propres services |

Aucune autre destination n'est contactée par le poste : la politique de sécurité de contenu
(`politique-contenu.conf`) limite scripts, styles, polices et images à l'origine de l'application,
et `connect-src` à cette origine plus le serveur média. Aucun CDN, aucune police externe, aucune
mesure d'audience. Les appels au moteur d'IA, à l'annuaire FHIR et aux autres services tiers sont
faits **par le serveur**, jamais par le poste.

## 3. Ports et protocoles (sortants, depuis le poste)

| Port | Protocole | Vers | Rôle | Obligatoire? |
|---|---|---|---|---|
| 443 | TCP, TLS (HTTPS) | Domaine de l'application | Application, API REST | **Oui** |
| 443 | TCP, TLS, montée en WebSocket | Domaine de l'application, `/ws/telesoin` | Temps réel (messages, présence, sonnerie des appels) — STOMP | **Oui** (repli dégradé sinon, §6) |
| 443 | TCP, TLS, WebSocket | Domaine de l'application, `/rtc` (`TELESOIN_MEDIA_ADRESSE=wss://<domaine>`, ADR-0131) | Signalisation des appels | **Oui** pour les appels |
| 443 | TCP, TLS (TURN sur TLS) | Domaine du relais | Média relayé des appels | **Oui** pour les appels si les deux lignes suivantes sont fermées |
| 30300 | UDP | `TELESOIN_MEDIA_IP` | Média direct (RTP/RTCP multiplexé) | Non — préféré s'il passe |
| 7981 | TCP | `TELESOIN_MEDIA_IP` | Média direct, repli TCP de LiveKit | Non |
| 80 | TCP | Domaine de l'application | Redirection vers 443 seulement | Non |

Le navigateur choisit lui-même la meilleure voie (ICE, politique `all`) : UDP direct, puis TCP
direct, puis relais TLS. Un poste limité au 443 joint l'appel par le relais sans rien demander.

**Côté hébergement** (pour mémoire, sans effet sur le réseau de l'organisme) : 443/TCP public vers
le relais — adresse IP dédiée, ou aiguillage SNI du 443 de l'hôte vers le port TLS du relais (5349)
en passage TLS sans terminaison 🏗️; en production sur Azure, **adresse IP publique dédiée** sur Azure Load Balancer
(ADR-0133, [15](15_hebergement_de_production_azure.md) § 4), non éprouvée; ports d'allocation du relais 49160-49200/UDP locaux à l'hôte.

**Services internes auto-hébergés** (serveur de démonstration OVH, profil Compose `auto-heberge`, ADR-0161) : le
coffre de clés OpenBao (`cles`, 8200/TCP en TLS; 8201 de grappe, inemployé à un nœud) et l'entrepôt des documents
MinIO (`documents`, 9000/TCP en TLS) ne sont joignables que depuis le réseau interne de la pile, par l'API seule,
certificat vérifié contre l'autorité des liens internes, nom compris. **Aucun port publié**, ni sur l'hôte ni vers le
relais central : rien à ouvrir au pare-feu OVH, rien à autoriser côté postes. La production sur Azure emploie Key
Vault et Blob (ADR-0133) : ces deux services n'y tournent pas.

## 4. DNS

- Résolution publique des noms du §2 (enregistrements A/AAAA dans Azure DNS en production, ADR-0133 🏗️). Aucun
  enregistrement interne, aucune zone de l'organisme à modifier.
- Enregistrement CAA recommandé pour l'autorité de certification retenue (déploiement de référence :
  Let's Encrypt).

## 5. Certificats

- Certificats **publics** (autorité reconnue par les magasins par défaut de Windows, Edge, iOS et
  Android) pour le domaine de l'application et pour celui du relais 🏗️. **Aucun certificat à installer
  sur les postes**, aucune autorité privée.
- TLS 1.2 au minimum sur le relais (`--no-tlsv1 --no-tlsv1_1`); la configuration TLS du relais HTTPS
  frontal relève de l'hébergement (Devis 16.9, fiche TLS à produire).
- **Inspection TLS** : les flux sont de l'HTTPS et du TURN sur TLS ordinaires. Un mandataire qui
  déchiffre et rechiffre doit laisser passer la montée en WebSocket (§6). Le TURN sur TLS ne peut pas
  être ré-signé par un mandataire sans que le navigateur le refuse : le domaine du relais devrait être
  exclu de l'inspection 🏛️ (à confirmer avec l'organisme, c'est une exclusion par domaine, non une
  réduction générale des contrôles).

## 6. Mandataires (proxys), WebSocket et temps réel

- Le mandataire de l'organisme doit accepter la **montée en WebSocket** (`Upgrade: websocket`) vers
  le domaine de l'application. La connexion est longue : le serveur la garde ouverte jusqu'à 1 h
  (`proxy_read_timeout 3600s`).
- Si la montée est refusée ou la connexion coupée, le client reprend **3 fois** à délai doublé à
  partir de 2 s, puis passe en **mode dégradé** affiché à l'écran, avec rechargement périodique
  (`ServiceTempsReel`, `TENTATIVES_MAXIMALES = 3`, `DELAI_INITIAL_MS = 2000`). Aucune fonction n'est
  perdue; seule l'immédiateté l'est.
- Aucun SSE (Server-Sent Events) n'est employé.
- Les appels passent par un mandataire HTTP seulement pour la signalisation : le navigateur n'emploie
  pas de mandataire HTTP pour le média WebRTC. C'est la raison d'être du relais TURN sur 443.

## 7. Application mobile (usager)

- HTTPS 443 vers l'API seulement (`EXPO_PUBLIC_RACINE_API`). Pas de WebSocket : l'application
  interroge le serveur périodiquement (`App.tsx`), pour ménager la batterie.
- **Aucune notification poussée n'est implémentée aujourd'hui** (pas d'APNs, de FCM ni de service
  Expo Push dans le code) : rien à autoriser à ce titre. Si elles sont ajoutées, la présente fiche
  devra lister les domaines d'Apple et de Google concernés.
- L'application intervenant n'existe pas encore (Devis 23.7).

## 8. Bande passante et latence

Aucune mesure n'a été faite sur l'hébergement cible : les valeurs ci-dessous sont des **ordres de
grandeur à valider** par l'essai de charge (`10_sla_sli_slo_essais_de_charge.md`), non des
engagements.

- Application et API : trafic de pages et de JSON, faible; le temps réel est un filet de messages.
- Appels : LiveKit adapte le débit (`adaptiveStream`, `dynacast`, `ServiceAppels`). La vidéo
  d'une personne se compte en centaines de kbit/s à quelques Mbit/s; l'audio seul en dizaines de
  kbit/s. Un appel relayé passe par TCP/TLS : la perte de paquets s'y traduit en latence plutôt
  qu'en coupure.
- Salles plafonnées à 6 participants (`max_participants`).

## 9. Reprise après une interruption de communication

| Flux | Comportement | Source |
|---|---|---|
| Temps réel (WebSocket) | 3 reprises à délai doublé, puis mode dégradé visible et rechargement périodique; compteur remis à zéro après 30 s de connexion saine | `service-temps-reel.ts` |
| Appel en cours | Reconnexion gérée par la bibliothèque LiveKit; à la déconnexion définitive, l'appel est quitté proprement; un appel non rejoint est clos « manqué » par le serveur (ADR-0021) | `service-appels.ts`, `PasserUnAppel` |
| Entrée dans un appel | Jeton de 5 min demandé à chaque entrée; identifiants du relais valables 4 h, recalculés à chaque entrée | `EmetteurJetonLiveKit`, `RelaisTurn` |
| Application mobile | File d'envoi locale des mesures, renvoyée au retour du réseau | `file-envoi.ts` |

## 10. Déclaration — aucune réduction des fonctions de sécurité des postes (Devis 23.5)

La solution **n'exige la désactivation, la réduction ni le contournement d'aucune fonction de
sécurité** des postes et appareils de l'organisme :

- **Aucun composant installé** sur le poste web : ni extension, ni module, ni agent, ni certificat;
  aucun droit administratif (navigateur à jour seulement, Devis 23.11).
- **Politique de sécurité de contenu stricte** servie par l'application (origine propre seulement),
  sans `unsafe-eval`; témoin de session `HttpOnly`.
- **Aucune ouverture de port particulière** : avec le relais TURN sur 443/TLS (ADR-0048), le 443
  sortant suffit à toutes les fonctions, appels compris. Les ports 30300/UDP et 7981/TCP restent
  employés **s'ils sont déjà ouverts**, jamais exigés.
- **Aucun secret confié au poste** : le secret du relais reste au serveur; le poste ne reçoit que
  des identifiants éphémères, propres à la personne, remis après vérification de son droit de
  participer à l'appel (essai `ParcoursHttpCompletTest.relaisTurn443`, `RelaisTurnTest`).
- Caméra et micro : demandés par l'autorisation standard du navigateur, au moment de l'appel.

**Exceptions déclarées** (à faire approuver par l'organisme, 23.5) :

1. 🏛️ **Exclusion du domaine du relais de l'inspection TLS**, si l'organisme en pratique une
   (§5). Sans elle, les appels d'un poste limité au 443 échouent; les autres fonctions ne sont pas
   touchées.
2. 🏛️ **Montée en WebSocket** autorisée par le mandataire (§6). Sans elle, la solution fonctionne en
   mode dégradé, sans immédiateté.

**Preuve au bac à sable (ADR-0131, 2026-11-26)** : `PareFeuLimiteAu443Test` simule un poste dont le pare-feu
(iptables) refuse toute sortie sauf TCP/443, avec un vrai Chromium qui vérifie les certificats; il y parcourt
l'interface, l'API, le WebSocket temps réel et un appel (signalisation `/rtc` par le relais TLS, média par le relais
TURN en TLS sur le 443 d'une adresse IP dédiée), et constate que les autres ports sont injoignables
(`telesoin/bac-a-sable/pare-feu-443`). **Reste à produire** : la même démonstration chez l'organisme, sur
l'hébergement réel et derrière son propre pare-feu, avec les noms et certificats publics — hors logiciel.
