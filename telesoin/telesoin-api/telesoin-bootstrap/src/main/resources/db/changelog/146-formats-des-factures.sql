--liquibase formatted sql

--changeset telesoin:146-formats-des-factures
--comment Critère 9.1 du Devis (ADR-0110, US-463) : formats d'import des factures décrits par l'établissement, en versions; leurs essais à blanc et leurs mises en vigueur, en ajout seul; version du format sur la facture, unité déclarée sur la ligne.
--
-- Aucune de ces tables ne nomme un usager : un essai ne garde du fichier que son empreinte et ses comptes. Elles
-- partent avec l'établissement à la destruction de fin de contrat.
create table format_de_facture (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    partenaire_id  uuid          references partenaire (identifiant),
    numero         integer       not null,
    nom            varchar(80)   not null,
    description    text          not null,
    cree_par       varchar(128)  not null,
    cree_le        timestamp     not null,
    constraint ck_format_de_facture_numero check (numero > 0)
);
create index ix_format_de_facture on format_de_facture (etablissement, cree_le);

create table essai_de_format_de_facture (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    format_id      uuid          not null references format_de_facture (identifiant),
    empreinte      varchar(64)   not null,
    lignes_lues    integer       not null,
    erreurs        integer       not null,
    par            varchar(128)  not null,
    le             timestamp     not null
);
create index ix_essai_de_format_de_facture on essai_de_format_de_facture (etablissement, format_id);

create table mise_en_vigueur_de_format (
    identifiant    uuid          primary key,
    rang           bigserial     not null,
    etablissement  varchar(32)   not null references etablissement (code),
    partenaire_id  uuid          references partenaire (identifiant),
    format_id      uuid          references format_de_facture (identifiant),
    motif          varchar(300)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null
);
create index ix_mise_en_vigueur_de_format on mise_en_vigueur_de_format (etablissement, le, rang);

alter table facture_de_prestataire add column format_id uuid references format_de_facture (identifiant);
alter table ligne_de_facture add column unite varchar(8);
alter table ligne_de_facture add constraint ck_ligne_de_facture_unite check (unite is null or unite in ('HEURE', 'VISITE'));

comment on table facture_de_prestataire is 'Facture d''un prestataire reçue, lue au format en vigueur et rapprochée (critère 9.1, ADR-0067, ADR-0110). En ajout seul; un numéro par prestataire.';
comment on column facture_de_prestataire.format_id is 'Version du format qui a lu la facture (format_de_facture.identifiant); NULL : format livré TFP1.';
comment on column ligne_de_facture.unite is 'Unité que la facture déclare (HEURE ou VISITE); NULL : celle du tarif.';
comment on table format_de_facture is 'Version d''un format d''import des factures, pour un prestataire ou pour tous (critère 9.1, ADR-0110). En ajout seul : une correction est une nouvelle version.';
comment on column format_de_facture.identifiant is 'Identifiant de la version.';
comment on column format_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column format_de_facture.partenaire_id is 'Prestataire dont les factures se lisent ainsi (partenaire.identifiant); NULL : tous ceux de l''établissement.';
comment on column format_de_facture.numero is 'Numéro de version, à partir de 1, par prestataire ou pour l''établissement.';
comment on column format_de_facture.nom is 'Nom du format.';
comment on column format_de_facture.description is 'Description du format en JSON : structure du fichier, colonnes, écriture des valeurs, correspondance des codes.';
comment on column format_de_facture.cree_par is 'Compte qui a décrit la version.';
comment on column format_de_facture.cree_le is 'Instant de la description (UTC).';
comment on table essai_de_format_de_facture is 'Essai à blanc d''une version de format sur un fichier, dont rien n''est conservé que l''empreinte (ADR-0110). En ajout seul.';
comment on column essai_de_format_de_facture.identifiant is 'Identifiant de l''essai.';
comment on column essai_de_format_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column essai_de_format_de_facture.format_id is 'Version essayée (format_de_facture.identifiant).';
comment on column essai_de_format_de_facture.empreinte is 'Empreinte SHA-256 du fichier essayé.';
comment on column essai_de_format_de_facture.lignes_lues is 'Lignes lues.';
comment on column essai_de_format_de_facture.erreurs is 'Lignes fautives; un essai réussi n''en a aucune et lit au moins une ligne.';
comment on column essai_de_format_de_facture.par is 'Compte qui a essayé.';
comment on column essai_de_format_de_facture.le is 'Instant de l''essai (UTC).';
comment on table mise_en_vigueur_de_format is 'Changement du format d''import en vigueur, pour un prestataire ou pour tous; le plus récent fait foi (ADR-0110). En ajout seul.';
comment on column mise_en_vigueur_de_format.identifiant is 'Identifiant du changement.';
comment on column mise_en_vigueur_de_format.rang is 'Ordre de saisie : départage deux changements du même instant.';
comment on column mise_en_vigueur_de_format.etablissement is 'Établissement propriétaire de la donnée.';
comment on column mise_en_vigueur_de_format.partenaire_id is 'Prestataire visé (partenaire.identifiant); NULL : tous ceux de l''établissement.';
comment on column mise_en_vigueur_de_format.format_id is 'Version mise en vigueur (format_de_facture.identifiant); NULL : retour au format hérité.';
comment on column mise_en_vigueur_de_format.motif is 'Motif du changement.';
comment on column mise_en_vigueur_de_format.par is 'Compte qui a décidé.';
comment on column mise_en_vigueur_de_format.le is 'Instant du changement (UTC).';

--changeset telesoin:146-formats-des-factures-postgres dbms:postgresql
--comment Critère 9.1 : un numéro de version par portée; cloisonnement par établissement (ADR-0090); ajout seul, que seule la destruction de fin de contrat (FONC-S07) lève.
create unique index uq_format_de_facture_numero on format_de_facture
    (etablissement, coalesce(partenaire_id, '00000000-0000-0000-0000-000000000000'::uuid), numero);
select telesoin_cloisonner('format_de_facture');
select telesoin_cloisonner('essai_de_format_de_facture');
select telesoin_cloisonner('mise_en_vigueur_de_format');
create trigger format_de_facture_ajout_seul before update or delete on format_de_facture
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger format_de_facture_sans_troncature before truncate on format_de_facture
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger essai_de_format_de_facture_ajout_seul before update or delete on essai_de_format_de_facture
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger essai_de_format_de_facture_sans_troncature before truncate on essai_de_format_de_facture
    for each statement execute function configuration_versionnee_en_ajout_seul();
create trigger mise_en_vigueur_de_format_ajout_seul before update or delete on mise_en_vigueur_de_format
    for each row execute function configuration_versionnee_en_ajout_seul();
create trigger mise_en_vigueur_de_format_sans_troncature before truncate on mise_en_vigueur_de_format
    for each statement execute function configuration_versionnee_en_ajout_seul();
