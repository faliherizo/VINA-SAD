--liquibase formatted sql

--changeset telesoin:152-grilles-tarifaires
--comment Critère 9.1 du Devis (US-469) : grilles tarifaires des prestataires importées en CSV, mises en vigueur par versions datées, et leurs tarifs.
create table grille_tarifaire (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    partenaire_id  uuid          not null references partenaire (identifiant),
    numero         integer       not null,
    empreinte      varchar(64)   not null,
    tarifs         integer       not null,
    motif          varchar(300)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    constraint uq_grille_tarifaire_numero unique (etablissement, partenaire_id, numero),
    constraint ck_grille_tarifaire_tarifs check (tarifs > 0)
);

create table tarif_de_grille (
    grille_id      uuid          not null references grille_tarifaire (identifiant),
    tarif_id       uuid          not null references tarif_d_entente (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    primary key (grille_id, tarif_id)
);
create index ix_tarif_de_grille_tarif on tarif_de_grille (tarif_id);

comment on table grille_tarifaire is 'Version de la grille tarifaire d''un prestataire, importée en CSV et mise en vigueur avec un motif (critère 9.1, US-469). En ajout seul : une grille corrigée est une version de plus, dont les tarifs l''emportent sur les plus anciens.';
comment on column grille_tarifaire.identifiant is 'Identifiant de la version.';
comment on column grille_tarifaire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column grille_tarifaire.partenaire_id is 'Prestataire (partenaire.identifiant).';
comment on column grille_tarifaire.numero is 'Numéro de version, à partir de 1, par prestataire.';
comment on column grille_tarifaire.empreinte is 'Empreinte SHA-256 du fichier importé.';
comment on column grille_tarifaire.tarifs is 'Nombre de tarifs mis en vigueur.';
comment on column grille_tarifaire.motif is 'Motif de la mise en vigueur.';
comment on column grille_tarifaire.par is 'Compte qui l''a mise en vigueur.';
comment on column grille_tarifaire.le is 'Instant de la mise en vigueur (UTC).';
comment on table tarif_de_grille is 'Tarif d''entente inscrit par une version de grille tarifaire (US-469). En ajout seul.';
comment on column tarif_de_grille.grille_id is 'Version (grille_tarifaire.identifiant).';
comment on column tarif_de_grille.tarif_id is 'Tarif inscrit (tarif_d_entente.identifiant).';
comment on column tarif_de_grille.etablissement is 'Établissement propriétaire de la donnée.';

--changeset telesoin:152-grilles-tarifaires-postgres dbms:postgresql
--comment Critère 9.1 : cloisonnement par établissement (ADR-0090); ajout seul, que seule la destruction de fin de contrat (FONC-S07) lève.
select telesoin_cloisonner('grille_tarifaire');
select telesoin_cloisonner('tarif_de_grille');
create trigger grille_tarifaire_ajout_seul before update or delete on grille_tarifaire
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger grille_tarifaire_sans_troncature before truncate on grille_tarifaire
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger tarif_de_grille_ajout_seul before update or delete on tarif_de_grille
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger tarif_de_grille_sans_troncature before truncate on tarif_de_grille
    for each statement execute function configuration_versionnee_en_ajout_seul();
