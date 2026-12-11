--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 277 — Présence temps réel partagée, sur SQL Server (Devis 17.5; ADR-0191, ADR-0224; US-609-c)
--
-- Équivalent SQL Server de la 243, sans valeur par défaut sur renouvelee_a : RegistreDePresenceEnBase pose l'instant
-- lui-même, à l'horloge injectée de l'instance, à l'ouverture comme au renouvellement (ADR-0224). Instant absolu en
-- datetimeoffset(6). Table technique sans colonne etablissement, hors cloisonnement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:277-presence-partagee-entre-les-instances dbms:mssql
--comment ADR-0191, ADR-0224 : la présence des personnes connectées au temps réel est partagée entre les instances.
create table presence_temps_reel (
    instance      varchar(64)       not null,
    session_stomp varchar(128)      not null,
    utilisateur   varchar(320)      not null,
    renouvelee_a  datetimeoffset(6) not null,
    constraint pk_presence_temps_reel primary key (instance, session_stomp)
);
create index ix_presence_temps_reel_utilisateur on presence_temps_reel (utilisateur);
create index ix_presence_temps_reel_renouvelee on presence_temps_reel (renouvelee_a);
exec sys.sp_addextendedproperty N'MS_Description', N'Connexions temps réel ouvertes, partagées entre les instances de l''API pour dire qui est joignable (Devis 17.5, ADR-0191). Éphémère : une ligne disparaît à la déconnexion, ou passé sa validité si son instance s''est arrêtée.', N'SCHEMA', N'dbo', N'TABLE', N'presence_temps_reel';
--rollback drop table presence_temps_reel;
