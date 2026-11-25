# ADR-0063 — Moteur d'interface HL7 v2 (MLLP) et changements de situation reçus

- **Statut** : Proposé
- **Date** : 2026-11-22
- **Exigences** : Devis **19.3** (HL7 v2.3 ou supérieur; transfert sécurisé de fichiers), **19.4** (source MSH-3,
  date, statut, erreurs), **19.5** (files, interruptions, rejets, reprises et doublons sans perte, idempotent),
  **19.6** (aucune perte silencieuse, alerte, ACK/NACK détaillé), **19.12** (tableau de suivi des interfaces),
  **5.4** (changements de situation reçus des systèmes sources, via une alerte)
- **Story** : US-409 (lot J, partie J1)
- **Migration** : Liquibase 107
- **Questions ouvertes** : QR-24 (spécifications des interfaces de l'organisme : systèmes sources, version, codes de
  type de patient et de disposition), 5.4 « lorsque l'interface est disponible »

## Contexte et problème

Aucune interface avec les systèmes du réseau n'existait : pas de HL7 v2, pas de journal d'interface, pas de suivi. Les
changements de situation (hospitalisation, hébergement, décès, retour) se saisissaient à la main. Les spécifications
des systèmes sources de l'organisme ne sont pas connues.

## Facteurs de décision

- Le domaine ne dépend d'aucune bibliothèque : l'analyse ER7 y est éprouvée à 100 %.
- Rien n'est accusé AA avant d'être consigné; rien n'est perdu sans trace (19.6).
- Idempotence par la provenance (flux, MSH-3, MSH-10), tenue par la base (19.5).
- Le contenu nomme des usagers : chiffré au repos par la clé de l'établissement (ADR-0060), lu sous permission et
  journalisé; jamais recopié dans un message d'erreur ni au journal technique.
- Un nouveau type de message s'ajoute par un traitement, sans toucher le moteur (OCP).
- Les codes d'un système source (types de patient, dispositions de sortie) sont des paramètres de l'établissement.

## Options considérées

1. **Analyse ER7 dans le domaine, MLLP sur sockets du JDK, journal PostgreSQL** (retenue).
2. HAPI HL7v2 : écartée pour le domaine (dépendance lourde, modèles générés par version); un adaptateur la placerait
   derrière `TraitementDeMessage` si une validation par profil de conformité était exigée.
3. Moteur d'intégration externe (Mirth, Rhapsody) : écartée comme socle; l'organisme peut en placer un en amont, qui
   parlera MLLP au même port — rien ne change ici.

## Décision

Option 1.

- **Domaine** (`D/interfacage/`) : `MessageHl7` (segments, champs, composants, répétitions et échappements selon les
  délimiteurs déclarés), `EnTeteHl7` (MSH-3 à MSH-12, version 2.3 ou plus exigée), `HorodatageHl7` (heure de
  l'établissement à défaut de décalage), `AccuseHl7` (MSA AA/AE/AR, ERR lisible de 2.3 à 2.9 : code de la table 0357,
  segment, description), `RefusHl7`; `MessageDInterface` (provenance, empreinte, traitements en ajout seul; statut =
  dernier traitement hors doublons; seul un message non traité se reprend); `BilanDeFlux`; `ReglesDesSituations`
  (A01 : hospitalisation si PV1-2 = I, hébergement si PV1-18 est un type d'hébergement; A03 : décès, hébergement ou
  domicile selon PV1-36; décès si PID-30 = Y; survenue : EVN-6, sinon PV1-44/45 ou PID-29, sinon EVN-2 ou MSH-7);
  `ChangementDeSituation` (une décision : suspendre, la suspension nommée, ou écarter avec un motif); ports
  `DepotMessagesDInterface`, `DepotChangementsDeSituation`, `TraitementDeMessage`, `CompteurDesInterfaces`.
- **Application** : `MoteurHl7` — lire, admettre (module actif, source autorisée, traitement offert), traiter et
  consigner dans **une** transaction, accuser; un refus de contenu (AE) ou un rejet (AR) est consigné; une panne du
  traitement est consignée en erreur (207) et décrite au journal technique par sa nature et son lieu; un journal
  indisponible rend un AR « réémettez », sans rien consigner; un message déjà traité qui revient est un doublon (même
  accusé), un message non traité qui revient est repris, un même MSH-10 pour un autre contenu est refusé.
  `SignalerLesChangementsDeSituation` (traitement des ADT A01, A03, A04, A08, A31 : l'usager est rapproché par PID-3
  dont l'autorité CX-4 est le code, ou le code externe, d'un système du référentiel `systeme-source`; un usager
  introuvable est une erreur 204 qui se reprend après mise à jour de la fiche). `SuivreLesInterfaces` (tableau par
  flux, alertes ERREURS, REJETS, SILENCE; messages; diagnostic; contenu journalisé; reprise). `GererLesChangementsDeSituation`
  (à portée d'équipe; la suspension est celle de 5.11, faite sous ses propres droits, dans la même transaction que la
  décision).
- **Infrastructure** : `EcouteurMllp` (trames 0x0B … 0x1C 0x0D, plusieurs messages par connexion, fil virtuel par
  connexion, taille maximale : un message trop grand est rejeté sans être lu), TLS 1.3 par magasin PKCS #12;
  `DepotMessagesDInterfaceJdbc` (unicité de la provenance, `on conflict do nothing` : la course perdue devient un
  doublon), `DepotChangementsDeSituationJdbc`; `InterfacesController`, `ChangementsDeSituationController`; mesures
  Micrometer et règles Prometheus (`TelesoinInterfaceMessagesEnErreur`, `TelesoinInterfacePanne`,
  `TelesoinInterfaceIndisponible`).
- **Configuration** : module `interfaces` (requiert `planification`), permissions `suivi.consulter`,
  `messages.reprendre`, `messages.lire`, `situations.traiter`; paramètres de l'établissement : types d'hébergement,
  dispositions de décès, de domicile et d'hébergement, silence admis (heures). Les flux (code, établissement, port,
  sources autorisées, jeu de caractères) sont des réglages de l'installation.
- **Interface** : « Suivi des interfaces » (`/interfaces`) et « Changements de situation » (`/changements-de-situation`).

### Bac à sable

`InterfacesHl7SurPostgresTest` : un émetteur réel parle MLLP au port ouvert par l'application, sur PostgreSQL —
hospitalisation signalée, doublon déjoué, usager inconnu en erreur puis repris, suspension et écart décidés, message
trop grand et illisible rejetés, journal en ajout seul, contenu chiffré. `ConfigurationDesInterfacesTest` éprouve
l'écoute TLS 1.3 avec un certificat autosigné généré à l'essai.

## Conséquences

- Positives : 19.4, 19.5, 19.6 et 19.12 démontrables; 19.3 pour HL7 v2 (MLLP, MLLP/TLS); 5.4 démontrable sur
  messages ADT simulés.
- Négatives : les règles de lecture des ADT sont des hypothèses (table 0112, types d'hébergement) jusqu'aux
  spécifications des systèmes sources.
- Hors portée (à faire) : transfert sécurisé de fichiers (SFTP, 19.3) et I-CLSC (2.6, 19.8) — lot J2; index patient
  maître (19.9, 19.7) — J3; DCI (19.10) — J4; émission de messages (direction SORTANT prévue au journal).

## Complément (2026-11-25, US-465, Liquibase 150) — annulation d'un ADT

Une annulation d'admission (ADT^A11) ou de sortie (ADT^A13) reçue d'une source autorisée **annule de façon tracée**
le changement que cette même source avait dit de l'usager par l'événement annulé (A01, A03), le séjour (PV1-19)
désignant lequel quand la source le donne. Options considérées : (1) défaire d'office la décision — lever la
suspension, reprendre les services — écartée : un rétablissement silencieux d'un suivi est le risque que le
critère 5.4 veut prévenir; (2) ignorer l'annulation — écartée : l'équipe garderait une alerte fausse; (3) **retenue** :
l'annulation est consignée (`annulation_de_changement`, ajout seul), la décision déjà prise **demeure**, aucune
suspension n'est levée, et le changement **redevient à traiter** jusqu'à ce que l'équipe en **prenne acte** avec un
motif (`prise_en_acte_d_annulation`, acte journalisé). Un changement annulé ne se suspend plus. Une annulation qui
arrive avant ce qu'elle annule, ou qui ne désigne aucun changement signalé, est une erreur de contenu (AE, segment
PV1) qui se reprend; celle d'une visite sans incidence est accusée AA sans effet. Preuves : `JournalEtSituationsTest`,
`SituationsEtSuiviTest`, BDD US-465, `DepotsDInterfaceSurPostgresTest`, `InterfacesHl7SurPostgresTest`, e2e
`interfaces.spec.ts`.

## Décisions à faire valider

1. Systèmes sources autorisés et leurs codes (MSH-3, CX-4, PV1-18, PV1-36), version HL7 et jeu de caractères.
2. Mode d'accusé : original (retenu) ou amélioré (commit accept puis application accept).
3. Silence admis par flux, et destinataires des alertes de supervision.
4. Annulations : la source donne-t-elle le numéro de séjour (PV1-19) dans A11 et A13 ?
