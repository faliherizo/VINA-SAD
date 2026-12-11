--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 276 — Échecs du flux analytique partagés, sur SQL Server (critère 11.3, Devis 17.5; ADR-0210, ADR-0224; US-609-c)
--
-- Équivalent SQL Server de la 249. Instant absolu en datetimeoffset(6), jamais en datetime2 qui perdrait le décalage
-- (même règle que la propriété « horodatage » de la 251). Les instructions d'EchecsDuFluxJdbc sont communes aux deux
-- SGBD : seule la table manquait. Table technique sans colonne etablissement, hors cloisonnement.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:276-echecs-du-flux-analytique-partages dbms:mssql
--comment ADR-0210, ADR-0224 : le frein du flux analytique compte les échecs pour toutes les instances de l'API.
create table echec_du_flux_analytique (
    cle       varchar(128)      not null,
    survenu_a datetimeoffset(6) not null
);
create index ix_echec_du_flux_analytique_cle on echec_du_flux_analytique (cle, survenu_a);
create index ix_echec_du_flux_analytique_survenu on echec_du_flux_analytique (survenu_a);
exec sys.sp_addextendedproperty N'MS_Description', N'Échecs récents d''authentification au flux analytique, partagés entre les instances de l''API (critère 11.3, Devis 17.5; ADR-0210). Éphémère : rien n''y survit à la fenêtre du frein. Clé : empreinte SHA-256 du compte, jamais son nom en clair.', N'SCHEMA', N'dbo', N'TABLE', N'echec_du_flux_analytique';
--rollback drop table echec_du_flux_analytique;
