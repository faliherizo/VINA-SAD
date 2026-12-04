# ADR-0191 — Présence temps réel partagée entre les instances de l'API, renouvelée par chacune

- **Statut** : Accepté (2026-12-03); **réalisé** (Liquibase 243).
- **Date** : 2026-12-03
- **Exigences** : Devis **17.5** (haute disponibilité : plusieurs instances derrière un répartiteur), **6.7**
  (communication en temps réel : savoir qui est joignable)
- **S'appuie sur** : ADR-0049 (sessions, verrous et quotas partagés en base), ADR-0131 (diffusions temps réel par un
  courtier externe partagé), ADR-0022 (temps réel STOMP)
- **Migration** : 243 `presence_temps_reel`

## Contexte et problème

Depuis ADR-0049 et ADR-0131, plusieurs instances de l'API servent ensemble : sessions HTTP, verrous des tâches,
quotas et diffusions temps réel sont partagés. Un seul état restait propre à chaque instance : la **présence** — qui a
une connexion temps réel ouverte, donc qui est joignable (liste des correspondants, appel). Tenue en mémoire, elle ne
voyait que les connexions de son instance : derrière un répartiteur, une intervenante connectée à l'instance B
apparaissait hors ligne à la personne servie par l'instance A. La matrice gardait ce point dans le « Reste logiciel »
du critère 17.5.

La présence est la donnée la plus volatile de la plateforme : vraie une seconde, fausse la suivante. Une instance qui
s'arrête sans prévenir (panne, bascule de zone) ne peut pas effacer ses connexions; il ne faut pas pour autant laisser
ses personnes « en ligne » indéfiniment.

## Facteurs de décision

- Même règle observable qu'aujourd'hui : en ligne tant qu'une connexion est ouverte, deux onglets comptent pour deux.
- Aucune personne affichée en ligne plus de quelques dizaines de secondes après l'arrêt brutal de son instance.
- Pas de nouveau composant à exploiter si l'existant suffit; une seule horloge pour toutes les instances.
- Une instance seule (poste de développement, démonstration) ne doit rien gagner en complexité.

## Options considérées

1. **Table PostgreSQL renouvelée par chaque instance** — une ligne par connexion, renouvelée à intervalle; une ligne
   non renouvelée depuis la validité ne compte plus, puis s'efface.
2. **Présence publiée par le courtier** (événements de connexion diffusés à toutes les instances, chacune tenant une
   copie) — un abonné qui démarre ne connaît pas les connexions antérieures; il faudrait un état initial, donc un
   stockage, et une détection de l'instance disparue.
3. **Redis partagé** (ensembles à expiration) — fonctionnellement adapté, mais un service de plus à héberger,
   sauvegarder et chiffrer pour une seule donnée.

## Décision

Option 1. `RegistreDePresenceEnBase` (infrastructure) implémente le port inchangé `RegistreDePresence` :

- à la connexion STOMP, une ligne `(instance, session_stomp, utilisateur, renouvelee_a = now())`; à la déconnexion,
  la ligne s'efface;
- **chaque instance renouvelle ses lignes** toutes les 20 s (`OrdonnanceurDeLaPresence`), **sans verrou** : à la
  différence des autres tâches planifiées, chacune doit renouveler les siennes; elle efface au passage les lignes
  qu'aucune instance ne renouvelle plus (effacement idempotent);
- une ligne compte si `renouvelee_a` date de moins que la **validité** (60 s par défaut);
- à l'arrêt ordonné, l'instance efface ses lignes;
- l'horloge est celle de la base (`now()`), comme pour ShedLock;
- l'identifiant d'instance est tiré au démarrage (UUID).

Le choix suit celui du courtier (`ConfigurationDuCourtierTempsReel`) : courtier en mémoire → présence en mémoire;
courtier externe → présence en base. Réglages : `telesoin.tempsreel.presence.validite`
(`TELESOIN_TEMPSREEL_PRESENCE_VALIDITE`), `telesoin.tempsreel.presence.renouvellement-ms`.

## Conséquences

- Une personne servie par n'importe quelle instance est vue joignable par toutes; essayé avec deux instances réelles
  reliées par Artemis en TLS (`TempsReelSurPlusieursInstancesTest`).
- Après un arrêt brutal, ses connexions restent comptées au plus la validité (60 s), puis s'effacent.
- Une écriture par connexion et une mise à jour par instance toutes les 20 s : négligeable devant les sessions HTTP
  partagées.
- La table est technique (sans établissement, sans politique de sécurité au niveau des lignes, comme `spring_session`);
  ses suppressions sont admises par `AucuneSuppressionPhysiqueArchitectureTest` (état de connexion éphémère).
- Les deux implémentations passent le même contrat (`ContratDuRegistreDePresence`).

## Ce qui reste hors de cette décision

Le **serveur média** (LiveKit) reste en une instance : en servir plusieurs exige un Redis partagé par ses nœuds; et
les essais de bascule de nœud et de zone sur AKS (⛔ abonnement).
