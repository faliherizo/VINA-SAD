--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 275 — Sessions HTTP partagées et verrou des tâches planifiées, sur SQL Server (Devis 17.5; ADR-0049, ADR-0224;
--       US-609-c)
--
-- Équivalent SQL Server des tables spring_session, spring_session_attributes et verrou_ordonnanceur de la 093.
--
-- Sessions (Spring Session JDBC) : schéma de la bibliothèque (schema-sqlserver.sql), avec les écarts de la 093 et un
-- de plus :
--   - créé par Liquibase, jamais au démarrage;
--   - titulaire porté à 320 caractères (un identifiant de connexion peut être une adresse de courriel);
--   - attributs en varbinary(max) et non en image, type que SQL Server déprécie.
-- Les noms sont ceux qu'écrit la bibliothèque, en capitales (SPRING_SESSION, PRIMARY_ID…) : sous le classement sensible
-- à la casse de la base, un identifiant se compare à l'octet près, et Spring Session nomme la table des attributs
-- « %TABLE_NAME%_ATTRIBUTES ». La propriété spring.session.jdbc.table-name vaut donc SPRING_SESSION; PostgreSQL, qui
-- replie en minuscules tout identifiant non cité, continue de servir sa table spring_session (ADR-0224).
--
-- Verrou (ShedLock) : instants à l'horloge de la base, posés par SYSUTCDATETIME() (MsSqlServerTimeStatementsSource),
-- donc en datetime2 UTC, comme le timestamp UTC de PostgreSQL.
--
-- Tables techniques sans colonne etablissement : la 270-cloisonner-toute-table ne les cloisonne pas, et le rôle
-- telesoin_application les lit et les écrit par son droit sur le schéma dbo.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:275-sessions-http-partagees dbms:mssql
--comment ADR-0049, ADR-0224 : sessions HTTP partagées entre les instances de l'API (Spring Session JDBC).
create table SPRING_SESSION (
    PRIMARY_ID            char(36)     not null,
    SESSION_ID            char(36)     not null,
    CREATION_TIME         bigint       not null,
    LAST_ACCESS_TIME      bigint       not null,
    MAX_INACTIVE_INTERVAL int          not null,
    EXPIRY_TIME           bigint       not null,
    PRINCIPAL_NAME        varchar(320),
    constraint SPRING_SESSION_PK primary key (PRIMARY_ID)
);
create unique index SPRING_SESSION_IX1 on SPRING_SESSION (SESSION_ID);
create index SPRING_SESSION_IX2 on SPRING_SESSION (EXPIRY_TIME);
create index SPRING_SESSION_IX3 on SPRING_SESSION (PRINCIPAL_NAME);

create table SPRING_SESSION_ATTRIBUTES (
    SESSION_PRIMARY_ID char(36)       not null,
    ATTRIBUTE_NAME     varchar(200)   not null,
    ATTRIBUTE_BYTES    varbinary(max) not null,
    constraint SPRING_SESSION_ATTRIBUTES_PK primary key (SESSION_PRIMARY_ID, ATTRIBUTE_NAME),
    constraint SPRING_SESSION_ATTRIBUTES_FK foreign key (SESSION_PRIMARY_ID)
        references SPRING_SESSION (PRIMARY_ID) on delete cascade
);
exec sys.sp_addextendedproperty N'MS_Description', N'Sessions HTTP partagées entre les instances de l''API (Devis 17.5, ADR-0049). Éphémères : une session expire après l''inactivité fixée par l''établissement, au plus 8 h, et les expirées sont effacées chaque minute.', N'SCHEMA', N'dbo', N'TABLE', N'SPRING_SESSION';
exec sys.sp_addextendedproperty N'MS_Description', N'Attributs d''une session HTTP partagée : contexte de sécurité et cadre de session (ADR-0025), sérialisés.', N'SCHEMA', N'dbo', N'TABLE', N'SPRING_SESSION_ATTRIBUTES';
--rollback drop table SPRING_SESSION_ATTRIBUTES; drop table SPRING_SESSION;

--changeset telesoin:275-verrou-des-taches-planifiees dbms:mssql
--comment ADR-0049, ADR-0224 : une tâche planifiée ne s'exécute que sur l'instance qui obtient son verrou (ShedLock).
create table verrou_ordonnanceur (
    nom               varchar(64)  not null,
    verrouille_jusqua datetime2    not null,
    verrouille_a      datetime2    not null,
    verrouille_par    varchar(255) not null,
    constraint pk_verrou_ordonnanceur primary key (nom)
);
exec sys.sp_addextendedproperty N'MS_Description', N'Verrou des tâches planifiées (Devis 17.5, ADR-0049) : une ligne par tâche, tenue par l''instance qui l''exécute; instants UTC à l''horloge de la base.', N'SCHEMA', N'dbo', N'TABLE', N'verrou_ordonnanceur';
--rollback drop table verrou_ordonnanceur;
