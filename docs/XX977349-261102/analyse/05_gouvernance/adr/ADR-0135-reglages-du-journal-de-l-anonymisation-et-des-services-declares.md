# ADR-0135 — Réglages livrés pour les décisions de l'organisme : échanges d'interface au journal, période des témoins, identifiants de connexion à l'anonymisation, services déclarés devenus services rendus

- **Statut** : Accepté pour le logiciel; les décisions elles-mêmes restent à l'organisme (⛔, nommées plus bas)
- **Date** : 2026-11-26
- **Exigences** : Devis **8.5**, **16.12**, **16.13** / **18.13**, **16.14**
- **S'appuie sur** : ADR-0013 (journal chaîné), ADR-0047 et ADR-0081 (services déclarés par le partenaire), ADR-0043
  (services rendus), ADR-0063 (journal d'interface, 19.14), ADR-0086 (copies anonymisées), ADR-0115 (témoins externes
  du journal), ADR-0119 (services déclarés dans la facturation), ADR-0134 (base sans super-utilisateur)
- **Migration** : Liquibase 182 (`service_declare_rattache`); 183 réservée, **non utilisée**
- **Stories** : US-519 (8.5), US-520 (16.12), US-521 (16.13), US-522 (16.14)

## Contexte et problème

Quatre critères restaient 🟡 sur une question à l'organisme. Le principe retenu est le même pour les quatre : livrer le
**mécanisme réglable** (par établissement quand la question est celle d'un établissement, par installation sinon),
avec un défaut prudent et documenté, pour que la réponse de l'organisme ne demande plus de développement. Aucune règle
de l'organisme n'est inventée : la décision reste nommée ⛔.

1. **8.5** — un service déclaré par le partenaire et reconnu par l'équipe comptait dans la facturation (ADR-0119, si
   l'établissement le règle) mais ne devenait le service rendu d'aucune occurrence : le dossier et le suivi des
   interventions ne le voyaient pas.
2. **16.12** — le script d'anonymisation d'une copie ne traitait pas les identifiants de connexion du personnel (clés
   de rattachement : auteur, décideur, déclarant…), et la liste des textes libres réels à traiter n'existait pas.
3. **16.13 / 18.13** — les échanges d'interface (HL7, I-CLSC, DCI) étaient consignés au journal d'interface (19.14),
   pas au journal d'utilisation de l'établissement. Faut-il qu'ils figurent aux deux?
4. **16.14** — un témoin de tête n'était déposé au coffre qu'une fois l'heure : une réécriture de la fin de chaîne
   restait jusqu'à une heure sans témoin plus récent.

## Décisions

### 1. Service déclaré reconnu → service rendu de son occurrence (8.5)

- **Réglage** : le même que celui de l'ADR-0119, `facturerLesServicesDeclares` (module « facturation »), **éteint par
  défaut**. Allumé, l'établissement dit « un service déclaré reconnu compte comme un service rendu »; c'est une seule
  décision, et deux réglages auraient permis l'état incohérent « facturé comme rendu, absent du suivi ».
- **Mécanisme** : à la reconnaissance (et seulement à elle, une décision ne se prenant qu'une fois), le suivi des
  services rendus cherche l'**occurrence concernée** (`ServiceDeclareReconnu.occurrenceConcernee`) : la première du jour
  déclaré, au fuseau de l'établissement, active, du même usager, issue de la demande que couvre le mandat à son début
  prévu, avec un lieu, **sans service rendu**, et dont la fin (début prévu + durée déclarée) est passée. Il lui crée un
  service rendu **réalisé**, du début prévu pendant la durée déclarée, au lieu prévu, en **saisie administrative**
  signée par la personne qui reconnaît, la déclaration citée en provenance; la première intervention de la demande est
  constatée comme pour toute confirmation (critère 2.3).
- **Sans occurrence** (ou sans statut actif de nature « réalisé » au référentiel), rien n'est créé : le service reste
  une déclaration, comptée par la facturation comme avant (ADR-0119). On n'invente pas d'occurrence : planifier reste
  l'affaire de l'équipe.
- **Pas de double compte** : le rattachement est consigné (`service_declare_rattache`, Liquibase 182 : une ligne par
  service déclaré, un service rendu par ligne, en ajout seul, cloisonné, `usager_id` pour la destruction) et
  `ServicesDeclaresReconnusJdbc` écarte tout service rattaché : la facturation le compte une fois, par son service
  rendu.
- **Idempotent** : une occurrence qui a déjà son service rendu n'en reçoit pas un second; la clé primaire refuse un
  second rattachement; la décision et le rattachement s'écrivent dans la même transaction (`TransactionUnique`).
- **Journalisé** : acte `RATTACHER_UN_SERVICE_DECLARE` (clinique, avec l'usager), précision « déclaration, service
  rendu, occurrence »; la décision garde son acte `DECIDER_D_UN_SERVICE_DECLARE`.
- **Architecture** : le module des partenaires déclare le port `ServicesRendusDesServicesDeclares`; le suivi des
  services rendus offre `RattacherLesServicesDeclares`, qui ne connaît que ses propres types (`ServiceDeclareReconnu`);
  la composition (démarrage) traduit l'un dans l'autre, car « services-rendus » ne requiert pas « partenaires »
  (`ModulesDeclaresArchitectureTest`). La transaction est passée au module comme un simple `Consumer<Runnable>` :
  le port `TransactionUnique` appartient à la planification, que les partenaires ne requièrent pas. Aucun module ne lit
  les tables de l'autre.

### 2. Identifiants de connexion et textes libres à l'anonymisation (16.12)

- **Traitement `identifiant`** : « compte-<16 signes> », dérivé d'un sel propre à l'exécution et jamais conservé :
  **stable** dans toute la base (une même valeur d'origine donne partout le même pseudonyme, ce qui garde cohérents
  auteur, décideur, déclarant et compte), **non réversible** (le sel est oublié). Seize signes plutôt que huit :
  l'unicité d'un compte ne doit pas buter sur une collision. Un UUID (identité métier d'un usager titulaire, clé de sa
  fiche) reste intact.
- **Intégrité référentielle** : traiter une colonne lève les clés étrangères qui la relient, pseudonymise d'elle-même
  chaque colonne qui la référence, puis **repose** les clés avant la validation — PostgreSQL revérifie alors chaque ligne;
  une référence rompue fait tout échouer, sans rien écrire. Une colonne n'est traitée qu'une fois.
- **Liste** : `compte_utilisateur.identifiant` et `identifiant_metier`, `compte_role.compte`,
  `equipe_membre.identifiant_utilisateur`, `consentement.beneficiaire`, et, **par motif**, toute colonne textuelle
  nommée `*_par` ou `auteur` de toute table (« * *_par identifiant ») — une migration future est couverte sans
  retoucher la liste; un motif qui ne désigne rien fait tout échouer. L'essai `AnonymisationSurPostgresTest` cherche
  chaque identifiant de connexion d'origine dans **toutes** les colonnes textuelles. Une valeur technique d'auteur
  (« systeme », « ordonnanceur ») reçoit, elle aussi, son pseudonyme : la copie n'en perd que le nom.
- **Textes libres réels** : second fichier `textes-libres.conf`, lu par défaut, même format, **vide** (exemples
  commentés) : la liste est celle de l'organisme. Une colonne chiffrée au repos ne s'y met pas (le fichier le dit).
- **Garde-fou** : la vérification finale refuse de valider si un compte garde un identifiant d'origine.

### 3. Échanges d'interface aussi au journal d'utilisation (16.13 / 18.13)

- **Réglage** : `consignerAuJournalDUtilisation`, module « interfaces », par établissement, **vrai par défaut**. C'est
  le plus protecteur : un échange de renseignements avec un autre système est une « transmission » au sens de 16.13,
  et l'établissement qui ne consulte que son journal d'utilisation doit l'y trouver. L'éteindre ne retire rien au
  journal d'interface, qui reste la trace complète (19.14).
- **Mécanisme** : `EchangesDInterfaceAuJournal` enveloppe le journal d'interface (`@Primary` devant
  `DepotMessagesDInterfaceJdbc`) : chaque message consigné et chaque traitement ajouté (reprise, doublon) donne une
  entrée `CONSIGNER_UN_ECHANGE_D_INTERFACE`, auteur celui du traitement.
- **Sans donnée clinique** : flux, direction, source, numéro de contrôle, statut et identifiant du message au journal
  d'interface — ni contenu, ni description, ni usager.
- **Panne** : une panne du journal d'utilisation ne défait pas l'échange (même règle que les notifications, US-474).

### 4. Période de dépôt des témoins (16.14)

- **Réglage** : `telesoin.journal.ancrage.periode` (`TELESOIN_ANCRAGE_PERIODE`), de **5 à 60 minutes**, **15 minutes par
  défaut** (au lieu d'une heure). Hors bornes, l'API ne démarre pas (`PeriodeDesTemoins`). Réglage d'installation et
  non d'établissement : un seul ordonnanceur dépose pour tous.
- **Pourquoi 15 minutes** : la fenêtre sans témoin est divisée par quatre; le coût reste faible, car un dépôt ne
  **lit** qu'un en-tête (`HEAD`) tant que la tête n'a pas bougé et n'écrit un objet que si la chaîne a avancé : au plus
  quatre objets de ~100 octets par heure et par établissement, conservés 366 jours.
- **Verrou** : tenu au moins 4 minutes (sous la plus courte période) : deux instances ne déposent pas au même passage
  et aucun passage n'est sauté. L'ancien `lockAtLeastFor` de 45 minutes aurait fait sauter des passages.

## Options écartées

- **8.5 — Second réglage distinct** (« rattacher » séparé de « facturer ») : permettait un service compté comme rendu
  mais absent du suivi, ou l'inverse. **Créer une occurrence** quand aucune n'existe : ce serait planifier à la place
  de l'équipe. **Rattacher à une occurrence qui a déjà son service rendu** : le second service déclaré du même jour
  disparaîtrait de la facturation.
- **16.12 — Hachage sans sel** des identifiants : réversible par dictionnaire (les identifiants de connexion sont
  devinables). **Désactiver les clés étrangères** par `session_replication_role` seulement : indisponible sans
  super-utilisateur (ADR-0134), et rien ne revérifierait l'intégrité. **Liste de textes libres par défaut active** :
  ce serait arrêter à la place de l'organisme quels textes sont identifiants, et risquer d'écrire en clair dans une
  colonne chiffrée.
- **16.13 — Défaut éteint** : moins protecteur, et 16.13 nomme les transmissions sans distinguer leur destinataire.
  **Copier le contenu ou la description** au journal d'utilisation : y ferait entrer des renseignements cliniques.
- **16.14 — Période d'une minute** : chevaucherait le verrou et multiplierait les lectures sans gain réel. **Dépôt à
  chaque écriture au journal** : couplerait chaque acte à la disponibilité du coffre.

## Conséquences

- Un établissement règle 8.5 et 16.13 à l'écran des paramètres des modules (aucune nouvelle adresse d'API); la période
  des témoins se règle au déploiement.
- Le journal d'utilisation grossit d'une entrée par échange d'interface et par traitement tant que le réglage est
  allumé; les volumes HL7 attendus restent de l'ordre de ceux des consultations.
- Une copie anonymisée ne garde aucun identifiant de connexion réel; ses comptes, renommés, ne se connectent plus sous
  leurs anciens noms (la procédure les désactivait déjà, document 19 § 4). Le journal d'utilisation de la copie, s'il
  porte des auteurs pseudonymisés, ne se vérifie plus contre sa chaîne d'origine : la copie n'est pas une preuve.

## Reste à l'organisme (⛔)

- 8.5 : allumer ou non `facturerLesServicesDeclares` selon les règles de facturation des ententes (9.1).
- 16.12 : valider la procédure; arrêter la liste des textes libres réels (`textes-libres.conf`) et compléter, au vu de
  ses données, les colonnes d'identifiants de connexion propres à son installation.
- 16.13 / 18.13 : confirmer que les échanges d'interface figurent aux deux journaux (défaut) ou au seul journal
  d'interface.
- 16.14 : la période (15 minutes par défaut) peut être fixée autrement entre 5 et 60 minutes par la politique écrite.
