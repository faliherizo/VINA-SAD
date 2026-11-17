--liquibase formatted sql

--changeset vina:025-dossier-de-sante
--comment: Fiche maladie, allergies, médication et consultations — décisions AD-31 à AD-36.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — dossier de santé
--
-- Le socle existant range diagnostic, allergies et précautions dans sept champs
-- de texte libre. C'est commode à saisir et inexploitable ensuite : on ne peut
-- ni filtrer une cohorte sur un problème, ni dire depuis quand il est actif, ni
-- savoir si une allergie a été relue. Ces tables remplacent ce texte par des
-- objets datés et imputables (AD-32) ; le texte demeure, comme *précision*
-- attachée à chaque objet.
--
-- Toutes les tables portent `etablissement`, et tous les index le préfixent :
-- c'est ce qui rend le cloisonnement gratuit en lecture plutôt que coûteux.
-- `sante_produit` fait exception — référentiel public, sans renseignement de
-- santé (AD-35) — et l'exception est nommée à l'endroit où elle apparaît.
-- ---------------------------------------------------------------------------

create table sante_probleme (
    identifiant        uuid          primary key,
    usager_id          uuid          not null,
    etablissement      varchar(32)   not null,
    libelle            varchar(200)  not null,
    -- Codage facultatif (AD-33) : exiger un code ferait saisir un « code le plus
    -- proche », qui a l'apparence de la précision sans en avoir la valeur.
    -- Les deux colonnes vont ensemble ou pas du tout.
    systeme_de_codage  varchar(16),
    code               varchar(32),
    constate_a         timestamp     not null,
    precision_clinique varchar(2000),
    consigne_a         timestamp     not null,
    consigne_par       varchar(128)  not null,
    statut             varchar(16)   not null,
    resolu_a           timestamp,
    resolu_par         varchar(128),
    -- Rien ne s'efface : une saisie erronée se marque, avec son motif. Un
    -- diagnostic effacé rend incompréhensible la décision qui s'y appuyait.
    errone_motif       varchar(500),
    errone_par         varchar(128),
    constraint ck_sante_probleme_codage
        check ((systeme_de_codage is null and code is null)
            or (systeme_de_codage is not null and code is not null))
);

create index idx_sante_probleme_dossier
    on sante_probleme (etablissement, usager_id, constate_a desc);

-- Sert l'arbitrage du doublon (règle P6) : deux problèmes actifs de même code
-- feraient compter la même personne deux fois dans une cohorte.
create index idx_sante_probleme_code
    on sante_probleme (etablissement, usager_id, systeme_de_codage, code);

create table sante_allergie (
    identifiant        uuid          primary key,
    usager_id          uuid          not null,
    etablissement      varchar(32)   not null,
    substance          varchar(160)  not null,
    categorie          varchar(24)   not null,
    criticite          varchar(32)   not null,
    reaction           varchar(1000),
    consignee_a        timestamp     not null,
    consignee_par      varchar(128)  not null,
    statut             varchar(16)   not null,
    revisee_a          timestamp,
    revisee_par        varchar(128),
    motif_de_revision  varchar(500)
);

create index idx_sante_allergie_dossier
    on sante_allergie (etablissement, usager_id, criticite desc);

-- ---------------------------------------------------------------------------
-- Une liste d'allergies vide ne dit pas si la personne n'en a aucune ou si
-- personne ne le lui a demandé. Ce sont deux situations cliniques opposées :
-- la première autorise, la seconde impose de vérifier. D'où cette table.
-- ---------------------------------------------------------------------------
create table sante_statut_allergique (
    usager_id     uuid         primary key,
    etablissement varchar(32)  not null,
    etat          varchar(24)  not null,
    declare_a     timestamp,
    declare_par   varchar(128)
);

create index idx_sante_statut_allergique
    on sante_statut_allergique (etablissement, usager_id);

-- ---------------------------------------------------------------------------
-- Répertoire des produits — la seule table sans `etablissement`.
--
-- Importé périodiquement hors ligne, jamais interrogé en direct (AD-35) : une
-- autocomplétion qui dépendrait d'un service tiers rendrait la saisie
-- impossible pendant une panne de ce tiers, au moment précis où une infirmière
-- consigne un traitement d'urgence.
-- ---------------------------------------------------------------------------
create table sante_produit (
    code          varchar(32)  primary key,
    denomination  varchar(240) not null,
    nom_generique varchar(240),
    forme         varchar(120),
    teneur        varchar(120),
    actif         boolean      not null,
    importe_a     timestamp    not null
);

create index idx_sante_produit_denomination on sante_produit (denomination);
create index idx_sante_produit_generique on sante_produit (nom_generique);

create table sante_medication (
    identifiant         uuid         primary key,
    usager_id           uuid         not null,
    etablissement       varchar(32)  not null,
    -- Sans clé étrangère vers `sante_produit`, à dessein : un produit retiré du
    -- répertoire ne doit pas rendre illisible le dossier d'une personne qui le
    -- prend encore. La dénomination saisie est donc conservée à côté du code.
    produit_code        varchar(32),
    denomination_saisie varchar(240) not null,
    posologie           varchar(240) not null,
    voie                varchar(24)  not null,
    -- La source porte le degré de confiance : tenir pour prescrit ce que la
    -- personne a déclaré de mémoire ferait conclure à une non-observance là où
    -- il n'y a qu'un souvenir approximatif.
    source              varchar(24)  not null,
    prescripteur        varchar(160),
    debut_a             timestamp    not null,
    consignee_a         timestamp    not null,
    consignee_par       varchar(128) not null,
    derogation_allergie varchar(500),
    fin_a               timestamp,
    motif_arret         varchar(500),
    arretee_par         varchar(128),
    constraint ck_sante_medication_periode check (fin_a is null or fin_a >= debut_a),
    constraint ck_sante_medication_arret
        check ((fin_a is null and motif_arret is null)
            or (fin_a is not null and motif_arret is not null))
);

create index idx_sante_medication_dossier
    on sante_medication (etablissement, usager_id, debut_a desc);

create table sante_consultation (
    identifiant            uuid         primary key,
    usager_id              uuid         not null,
    etablissement          varchar(32)  not null,
    type                   varchar(40)  not null,
    motif                  varchar(500) not null,
    realisee_a             timestamp    not null,
    consignee_a            timestamp    not null,
    auteur                 varchar(128) not null,
    -- Le référentiel est cité *avec sa version* : un protocole révisé ne réécrit
    -- pas les consultations passées.
    referentiel_code       varchar(64),
    referentiel_titre      varchar(256),
    referentiel_version    integer,
    consultation_rectifiee uuid,
    -- Signes vitaux en colonnes typées, non en paires clé-valeur : une
    -- température sans voie de mesure est ininterprétable — 38,2 axillaire et
    -- 38,2 rectal ne décrivent pas le même état.
    temperature            numeric(5,2),
    temperature_voie       varchar(16),
    tension_systolique     integer,
    tension_diastolique    integer,
    frequence_cardiaque    integer,
    frequence_respiratoire integer,
    saturation             integer,
    glycemie               numeric(6,2),
    poids                  numeric(6,2),
    statut                 varchar(16)  not null,
    constat                varchar(4000),
    niveau_urgence         varchar(32),
    suite                  varchar(1000),
    close_a                timestamp,
    rectifiee_par          uuid,
    constraint ck_sante_consultation_temperature
        check ((temperature is null and temperature_voie is null)
            or (temperature is not null and temperature_voie is not null))
);

create index idx_sante_consultation_dossier
    on sante_consultation (etablissement, usager_id, realisee_a desc);

-- ---------------------------------------------------------------------------
-- Contexte figé à la clôture (AD-34).
--
-- Duplication assumée, de la même nature que les colonnes de seuil recopiées
-- dans `alerte` : sans elle, résoudre un problème aujourd'hui ferait disparaître
-- de la consultation de mars le problème sur lequel la décision reposait.
--
-- Rendu textuel plutôt que par identifiants : la copie doit rester lisible dans
-- dix ans, même si le produit a été retiré du répertoire ou l'allergie infirmée.
-- ---------------------------------------------------------------------------
create table sante_consultation_contexte_probleme (
    consultation_id uuid         not null references sante_consultation (identifiant),
    rang            integer      not null,
    libelle         varchar(400) not null,
    primary key (consultation_id, rang)
);

create table sante_consultation_contexte_medicament (
    consultation_id uuid         not null references sante_consultation (identifiant),
    rang            integer      not null,
    libelle         varchar(400) not null,
    primary key (consultation_id, rang)
);

create table sante_consultation_contexte_allergie (
    consultation_id uuid         not null references sante_consultation (identifiant),
    rang            integer      not null,
    libelle         varchar(400) not null,
    primary key (consultation_id, rang)
);
