--liquibase formatted sql

--changeset telesoin:093-haute-disponibilite-de-l-api
--comment Lot TI 13 (critères 17.5 et 19.2 du Devis, ADR-0049) : sessions HTTP partagées, verrou des tâches planifiées, compteur de quotas partagé.
--
-- Trois tables techniques, sans colonne d'établissement, que toutes les instances de l'API lisent et
-- écrivent : c'est ce qui permet d'en démarrer plusieurs derrière un répartiteur sans perdre de
-- session à la bascule, sans exécuter deux fois une tâche planifiée et sans multiplier les quotas.

-- Sessions HTTP (Spring Session JDBC). Schéma de la bibliothèque, à deux écarts près : la table est
-- créée par Liquibase et non au démarrage (le schéma reste sous la seule responsabilité des
-- migrations), et le nom du titulaire est porté à 320 caractères — un identifiant de connexion peut
-- être une adresse de courriel.
create table spring_session (
    primary_id            char(36)     not null,
    session_id            char(36)     not null,
    creation_time         bigint       not null,
    last_access_time      bigint       not null,
    max_inactive_interval int          not null,
    expiry_time           bigint       not null,
    principal_name        varchar(320),
    constraint spring_session_pk primary key (primary_id)
);
create unique index spring_session_ix1 on spring_session (session_id);
create index spring_session_ix2 on spring_session (expiry_time);
create index spring_session_ix3 on spring_session (principal_name);

create table spring_session_attributes (
    session_primary_id char(36)     not null,
    attribute_name     varchar(200) not null,
    attribute_bytes    bytea        not null,
    constraint spring_session_attributes_pk primary key (session_primary_id, attribute_name),
    constraint spring_session_attributes_fk foreign key (session_primary_id)
        references spring_session (primary_id) on delete cascade
);

comment on table spring_session is 'Sessions HTTP partagées entre les instances de l''API (Devis 17.5, ADR-0049). Éphémères : une session expire après l''inactivité fixée par l''établissement, au plus 8 h, et les expirées sont effacées chaque minute.';
comment on column spring_session.primary_id is 'Identifiant technique de la ligne.';
comment on column spring_session.session_id is 'Identifiant de session porté par le témoin; renouvelé à chaque authentification.';
comment on column spring_session.creation_time is 'Ouverture de la session, en millisecondes depuis l''époque.';
comment on column spring_session.last_access_time is 'Dernière requête de la session, en millisecondes depuis l''époque.';
comment on column spring_session.max_inactive_interval is 'Inactivité tolérée par le conteneur, en secondes (borne haute; l''établissement fixe la sienne, plus courte).';
comment on column spring_session.expiry_time is 'Expiration, en millisecondes depuis l''époque.';
comment on column spring_session.principal_name is 'Identifiant de connexion du titulaire, pour fermer ses sessions; vide avant l''authentification.';
comment on table spring_session_attributes is 'Attributs d''une session HTTP partagée : contexte de sécurité et cadre de session (ADR-0025), sérialisés.';
comment on column spring_session_attributes.session_primary_id is 'Session à laquelle appartient l''attribut.';
comment on column spring_session_attributes.attribute_name is 'Nom de l''attribut.';
comment on column spring_session_attributes.attribute_bytes is 'Valeur sérialisée de l''attribut.';

-- Verrou des tâches planifiées (ShedLock) : une tâche ne s'exécute que sur l'instance qui obtient
-- son verrou. Les instants sont ceux de la base, seule horloge commune à toutes les instances.
create table verrou_ordonnanceur (
    nom               varchar(64)  not null,
    verrouille_jusqua timestamp    not null,
    verrouille_a      timestamp    not null,
    verrouille_par    varchar(255) not null,
    constraint pk_verrou_ordonnanceur primary key (nom)
);
comment on table verrou_ordonnanceur is 'Verrou des tâches planifiées (Devis 17.5, ADR-0049) : une ligne par tâche, tenue par l''instance qui l''exécute.';
comment on column verrou_ordonnanceur.nom is 'Nom de la tâche planifiée.';
comment on column verrou_ordonnanceur.verrouille_jusqua is 'Fin du verrou, à l''horloge de la base (UTC).';
comment on column verrou_ordonnanceur.verrouille_a is 'Prise du verrou, à l''horloge de la base (UTC).';
comment on column verrou_ordonnanceur.verrouille_par is 'Nom d''hôte de l''instance qui a pris le verrou.';

-- Compteur de quotas partagé (Devis 19.2) : une ligne par client et par fenêtre. La clé est une
-- empreinte : ni adresse ni identifiant de connexion n'y figurent en clair.
create table compteur_de_debit (
    cle           varchar(128)             not null,
    debut_fenetre timestamp with time zone not null,
    fin_fenetre   timestamp with time zone not null,
    nombre        bigint                   not null,
    constraint pk_compteur_de_debit primary key (cle, debut_fenetre)
);
create index ix_compteur_de_debit_fin on compteur_de_debit (fin_fenetre);
comment on table compteur_de_debit is 'Quotas de requêtes et freins d''authentification partagés entre les instances (Devis 19.2, 18.14; ADR-0049). Éphémère : les fenêtres closes sont effacées chaque minute.';
comment on column compteur_de_debit.cle is 'Empreinte SHA-256 du client (compte ou adresse) et du quota; jamais la valeur en clair.';
comment on column compteur_de_debit.debut_fenetre is 'Début de la fenêtre de comptage, aligné sur l''époque.';
comment on column compteur_de_debit.fin_fenetre is 'Fin (exclue) de la fenêtre de comptage.';
comment on column compteur_de_debit.nombre is 'Requêtes du client dans la fenêtre, refusées comprises.';
