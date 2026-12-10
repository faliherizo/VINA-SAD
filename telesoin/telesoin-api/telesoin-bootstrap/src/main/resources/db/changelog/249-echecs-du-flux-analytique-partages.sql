--liquibase formatted sql

--changeset telesoin:249-echecs-du-flux-analytique-partages
--comment Critère 17.5 du Devis (ADR-0210) : le frein du flux analytique (critère 11.3, ADR-0098) compte les échecs pour toutes les instances de l'API, comme les quotas et le frein de l'authentification (ADR-0049).
--
-- Table technique, sans colonne d'établissement, que toutes les instances lisent et écrivent : une ligne par échec
-- d'authentification au flux OData, sous l'empreinte SHA-256 du compte de lecture. Chaque échec noté efface ceux qui
-- sont sortis de la fenêtre du frein (15 minutes); une réussite efface ceux du compte.
create table echec_du_flux_analytique (
    cle       varchar(128)             not null,
    survenu_a timestamp with time zone not null
);
create index ix_echec_du_flux_analytique_cle on echec_du_flux_analytique (cle, survenu_a);
create index ix_echec_du_flux_analytique_survenu on echec_du_flux_analytique (survenu_a);

comment on table echec_du_flux_analytique is 'Échecs récents d''authentification au flux analytique, partagés entre les instances de l''API (critère 11.3, Devis 17.5; ADR-0210). Éphémère : rien n''y survit à la fenêtre du frein.';
comment on column echec_du_flux_analytique.cle is 'Empreinte SHA-256 du compte de lecture; jamais son nom en clair.';
comment on column echec_du_flux_analytique.survenu_a is 'Instant de l''échec, à l''horloge de l''instance qui l''a constaté.';
--rollback drop table echec_du_flux_analytique;
