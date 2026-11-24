# ADR-0100 — Bac à sable de supervision et source d'incidents du rapport d'exploitation

- **Statut** : Proposé
- **Date** : 2026-11-24
- **Exigences** : Devis **13.8** (rapport opérationnel : disponibilité, SLA, incidents significatifs, délais de
  prise en charge et de rétablissement, capacité), **14.1 à 14.5** (soutien, incidents, escalade, surveillance
  proactive et registre des incidents, incidents de sécurité)
- **S'appuie sur** : ADR-0049 (métriques par point d'entrée sous jeton, règles SLI, sonde synthétique),
  ADR-0046 (registres des changements et des vulnérabilités), ADR-0013 (journal d'utilisation)
- **Migration** : Liquibase **140** (`signal_d_alerte`, en ajout seul)
- **Story** : US-451
- **Dépendance externe** : E-15 (hébergeur, astreinte, outil de billetterie — Q-14.1, Q-14.2)

## Contexte et problème

Depuis ADR-0049, l'API publie ses métriques sous jeton et le dépôt porte des règles d'alerte
(`telesoin/outils/supervision/regles-prometheus.yml`), mais rien ne les exécute : aucun Prometheus, aucun
Alertmanager, et `promtool` n'avait jamais vu les règles (« syntaxe YAML seule »). Le rapport d'exploitation
(Devis 13.8, `02_architecture/11` § 11.4) n'a **aucune source** pour sa rubrique « incidents significatifs », ni pour
les délais de rétablissement : un incident n'existe aujourd'hui que dans la tête de qui l'a vu. L'hébergeur,
l'astreinte et l'outil de billetterie (ITSM) ne sont pas désignés (Q-14.1, Q-14.2). Il faut donc une chaîne
**éprouvée** de la règle à l'incident consigné, qui ne présume ni de l'hébergeur ni de l'ITSM.

## Décision

1. **Bac à sable de supervision**, profil `supervision` du `telesoin/docker-compose.yml` de développement :
   Prometheus 3.5 (collecte de `/actuator/prometheus` sous le jeton du collecteur, règles versionnées),
   Alertmanager 0.28 (routage), Grafana 12.1 (tableau des SLI, provisionné, en lecture seule). Images épinglées;
   consoles publiées sur la seule boucle locale; jetons et mot de passe en **secrets Docker tirés de
   l'environnement** (`.env`), jamais dans le dépôt.
2. **Règles d'alerte reliées aux engagements**, chacune avec une étiquette `gravite` (P1 à P4, Contrat
   10.19.03) : budget d'erreur de SLO-1 (P1), sonde synthétique — SLO-2 (P1), instance injoignable (P2), p95 des
   lectures — SLO-3 et des écritures — SLO-4 (P3), refus de quota (P3), interfaces HL7 en erreur, en panne,
   indisponibles (P3, P2, P1), connexions à la base en attente (P2), tas de la JVM presque comblé (P3). **Aucune
   règle sans série publiée** : la file des notifications et les sauvegardes n'ont pas de métrique (les
   sauvegardes sont chez l'hébergeur, SLO-9/10) et ne sont donc pas alertées — c'est dit dans le fichier.
3. **Règles éprouvées par les outils de Prometheus**, à chaque construction (`ReglesDeSupervisionPromtoolTest`,
   images `prom/prometheus` et `prom/alertmanager` par Testcontainers) : `promtool check rules`, **`promtool test
   rules`** (`essais-regles.yml` : chaque alerte se déclenche sur des séries de la forme publiée par l'API, à
   l'instant prévu, avec ses étiquettes et son résumé, et se tait quand l'engagement est tenu), `promtool check
   config`, `amtool check-config`.
4. **Routage vers un récepteur webhook Télésoin** : toutes les alertes, `send_resolved: true`, P1 et P2 notifiées
   sans attendre (`group_wait` 10 s); une instance injoignable inhibe ses alertes de latence et de capacité.
   L'astreinte et l'ITSM s'ajouteront comme récepteurs supplémentaires (`continue: true`), sans toucher au registre.
5. **Ports `SourceDIncidents` (lecture) et `JournalDesSignauxDAlerte` (écriture)** au domaine (`domain.incident`) :
   un `SignalDAlerte` par changement d'état (déclenchée, résolue); l'`IncidentDExploitation` se **lit** en
   regroupant les signaux d'une même occurrence (empreinte d'Alertmanager + début), jamais ne s'écrit; une alerte
   revenue après résolution est un nouvel incident. La gravité inconnue n'est pas un refus : l'incident est
   « non qualifié ». La cible de rétablissement n'est calculée que pour P1 et P2 (3 h d'horloge); P3 et P4 se
   comptent en heures de soutien, dont le calendrier n'est pas fixé (Q-14.2) : « aucun délai calculé » plutôt
   qu'un chiffre faux. Une réalisation JDBC (`RegistreDesIncidentsJdbc`, Liquibase 140) et un double en mémoire,
   soumis au même **contrat** (`ContratDuRegistreDesIncidents`, exécuté sur PostgreSQL réel).
6. **Stockage en ajout seul** : table `signal_d_alerte`, déclencheurs refusant `update`, `delete` et `truncate`;
   unicité (empreinte, début, état) : les notifications qu'Alertmanager répète tant qu'une alerte dure sont
   **reconnues et comptées**, non consignées deux fois. Table de la plateforme, sans `etablissement` : hors de la
   sécurité au niveau des lignes (ADR-0090) et exclue de l'export d'un établissement, motif écrit
   (`PerimetreDeLExport`).
7. **Récepteur** `POST /api/supervision/alertmanager` (format webhook version 4) : **chaîne de sécurité propre**
   (`ConfigurationRecepteurDAlertes`), **jeton porteur** `TELESOIN_ALERTMANAGER_JETON` comparé à temps constant,
   **distinct** du jeton du collecteur (qui lit les métriques n'écrit pas au registre); sans jeton configuré,
   l'adresse reste fermée (401). Pas de session ni de jeton anti-rejeu : Alertmanager n'en tient pas. Une alerte
   malformée est **écartée et comptée** sans faire refuser le groupe (Alertmanager ne renvoie pas une notification
   refusée en 4xx); une notification d'un autre format est refusée entière (422). L'appel n'a pas de personne à
   son origine : il n'est pas porté au journal d'utilisation, le registre en ajout seul est sa trace. Dans le
   contrôle des adresses orphelines (`telesoin-ui/outils/verifier-adresses.mjs`), il est classé **point d'entrée
   de système**, avec sa raison, comme `GET /actuator/health`.
8. **Affichage au rapport d'exploitation** : `GET /api/exploitation/incidents?mois=AAAA-MM` (réservé à
   l'exploitation, lecture journalisée `CONSULTER_LES_INCIDENTS_D_EXPLOITATION`) et l'écran **« Incidents
   d'exploitation »** (`/exploitation/incidents`, menu Administration) : par mois du calendrier du Québec, nombre
   par gravité (toutes les gravités, à zéro s'il le faut), en cours, délais dépassés, plus long rétablissement,
   chaque incident et la **source** des chiffres. La rubrique « incidents significatifs » du § 11.4 a désormais
   une source.
9. **Preuve de bout en bout sans simulation** : `SupervisionDeBoutEnBoutSurPostgresTest` démarre un
   **Alertmanager réel**, lui soumet une alerte de la forme que Prometheus lui envoie, et vérifie que la
   notification arrive au récepteur de l'API démarrée, sous jeton, jusqu'au registre sur PostgreSQL — puis la
   résolution. Le format du webhook est ainsi éprouvé tel qu'Alertmanager le produit.

## Options écartées

- **Écrire les incidents dans un outil ITSM** (ServiceNow, Jira Service Management) : aucun n'est désigné
  (Q-14.1); l'intégration se fera comme un récepteur d'Alertmanager de plus, ou comme une autre réalisation de
  `SourceDIncidents` si l'ITSM devient la référence — l'écran et le rapport n'en sauront rien.
- **Lire les incidents directement dans l'API d'Alertmanager** (`/api/v2/alerts`) : Alertmanager oublie une alerte
  résolue après sa rétention; le rapport mensuel exige un registre durable et inaltérable.
- **Lire `ALERTS` dans Prometheus** : même limite de rétention, et une dépendance de lecture de l'API vers la
  supervision qu'il faudrait authentifier dans l'autre sens.
- **Réutiliser le registre des événements de sécurité** (`EvenementDeSecurite`, Liquibase 046) : il est par
  établissement et porte un processus de signalement à l'organisme (Contrat 10.23.05) qu'un incident de
  disponibilité n'a pas; les mêler brouillerait les deux rapports.
- **Un seul jeton pour la collecte et le récepteur** : qui peut lire les métriques pourrait écrire au registre.
- **Webhook ouvert sans authentification sur le réseau interne** : contraire au refus par défaut; le récepteur
  écrit une donnée qui fait foi au rapport.
- **Rejeter une notification entière à la première alerte malformée** : Alertmanager ne la renverrait pas, et
  les alertes valides du groupe seraient perdues.
- **Calculer une cible pour P3 et P4 en heures d'horloge** : le Contrat les exprime en heures de soutien, dont
  le calendrier n'est pas fixé; un chiffre faux au rapport est pire qu'une absence dite.

## Conséquences

- Positives : la chaîne règle → alerte → incident consigné → rapport est éprouvée, sans simulation, à chaque
  construction; les règles ne peuvent plus dériver sans faire échouer `promtool test rules`; la rubrique
  « incidents significatifs » et les délais de rétablissement P1/P2 ont une source durable, en ajout seul.
- Négatives : trois images de plus au bac à sable (Prometheus, Alertmanager, Grafana); les essais par conteneurs
  allongent la construction (~1 min); la lecture d'une période relit les signaux commencés avant sa fin (volume
  d'une plateforme : quelques milliers par an).
- Reste — **externe** : hébergeur et supervision de production (multi-régions, rétention 13 mois), **astreinte**
  (récepteur P1/P2, Q-14.2), **outil de billetterie** (numéro de référence, suivi jusqu'à fermeture : 14.1, 14.2),
  délais de **prise en charge** et **mesures correctives** (l'ITSM), points de contact 24/7 (14.5), noms de la
  matrice d'escalade (14.3). Les critères 13.8 et 14.1 à 14.5 restent 🟡 : la supervision est éprouvée en bac à
  sable, non exploitée.
