--liquibase formatted sql

--changeset telesoin:111-facturation-des-prestataires
--comment Critère 9.1 du Devis (ADR-0067) : tarifs des ententes, factures de prestataires reçues, leurs lignes rapprochées avec l'autorisé et le réalisé, et leur décision; en ajout seul.

create table tarif_d_entente (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    entente_id         uuid          not null references entente_partenaire (identifiant),
    service_valeur_id  uuid          not null references valeur_referentiel (id),
    unite              varchar(8)    not null,
    prix_en_cents      bigint        not null,
    du                 date          not null,
    au                 date,
    inscrit_par        varchar(128)  not null,
    inscrit_le         timestamp     not null,
    constraint ck_tarif_d_entente_unite check (unite in ('HEURE', 'VISITE')),
    constraint ck_tarif_d_entente_prix check (prix_en_cents > 0),
    constraint ck_tarif_d_entente_periode check (au is null or au >= du)
);
create index ix_tarif_d_entente on tarif_d_entente (etablissement, entente_id);

create table facture_de_prestataire (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    partenaire_id  uuid          not null references partenaire (identifiant),
    numero         varchar(60)   not null,
    du             date          not null,
    au             date          not null,
    recue_par      varchar(128)  not null,
    recue_le       timestamp     not null,
    constraint uq_facture_de_prestataire_numero unique (etablissement, partenaire_id, numero),
    constraint ck_facture_de_prestataire_periode check (au >= du)
);
create index ix_facture_de_prestataire on facture_de_prestataire (etablissement, recue_le);

create table ligne_de_facture (
    facture_id          uuid           not null references facture_de_prestataire (identifiant),
    rang                integer        not null,
    etablissement       varchar(32)    not null,
    nam                 varchar(12)    not null,
    jour                date           not null,
    service             varchar(60)    not null,
    quantite            numeric(10, 2) not null,
    montant_en_cents    bigint         not null,
    montant_attendu     bigint,
    ecarts              varchar(300)   not null,
    primary key (facture_id, rang)
);
create index ix_ligne_de_facture_cle on ligne_de_facture (etablissement, nam, jour, service);

create table decision_sur_facture (
    facture_id     uuid          primary key references facture_de_prestataire (identifiant),
    etablissement  varchar(32)   not null,
    issue          varchar(12)   not null,
    motif          varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    constraint ck_decision_sur_facture_issue check (issue in ('APPROUVEE', 'CONTESTEE'))
);

comment on table tarif_d_entente is 'Tarif d''un service dans une entente avec un prestataire (critère 9.1, ADR-0067) : unité, prix unitaire en cents, période. En ajout seul.';
comment on column tarif_d_entente.identifiant is 'Identifiant du tarif.';
comment on column tarif_d_entente.etablissement is 'Établissement propriétaire de la donnée.';
comment on column tarif_d_entente.entente_id is 'Entente du tarif (entente_partenaire.identifiant).';
comment on column tarif_d_entente.service_valeur_id is 'Service tarifé (valeur_referentiel.id, type service-offert).';
comment on column tarif_d_entente.unite is 'HEURE ou VISITE.';
comment on column tarif_d_entente.prix_en_cents is 'Prix unitaire, en cents.';
comment on column tarif_d_entente.du is 'Premier jour du tarif.';
comment on column tarif_d_entente.au is 'Dernier jour du tarif, s''il est connu.';
comment on column tarif_d_entente.inscrit_par is 'Compte qui a inscrit le tarif.';
comment on column tarif_d_entente.inscrit_le is 'Instant de l''inscription (UTC).';
comment on table facture_de_prestataire is 'Facture d''un prestataire reçue au format TFP1 et rapprochée (critère 9.1, ADR-0067). En ajout seul; un numéro par prestataire.';
comment on column facture_de_prestataire.identifiant is 'Identifiant de la facture.';
comment on column facture_de_prestataire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column facture_de_prestataire.partenaire_id is 'Prestataire qui facture (partenaire.identifiant).';
comment on column facture_de_prestataire.numero is 'Numéro de la facture chez le prestataire.';
comment on column facture_de_prestataire.du is 'Premier jour de la période facturée.';
comment on column facture_de_prestataire.au is 'Dernier jour de la période facturée.';
comment on column facture_de_prestataire.recue_par is 'Compte qui a importé la facture.';
comment on column facture_de_prestataire.recue_le is 'Instant de l''import (UTC).';
comment on table ligne_de_facture is 'Ligne d''une facture de prestataire et ses écarts avec l''autorisé et le réalisé (critère 9.1). En ajout seul.';
comment on column ligne_de_facture.facture_id is 'Facture (facture_de_prestataire.identifiant).';
comment on column ligne_de_facture.rang is 'Rang de la ligne dans la facture, à partir de 1.';
comment on column ligne_de_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column ligne_de_facture.nam is 'NAM de l''usager tel que facturé.';
comment on column ligne_de_facture.jour is 'Jour du service facturé.';
comment on column ligne_de_facture.service is 'Code du service tel que facturé.';
comment on column ligne_de_facture.quantite is 'Quantité facturée, dans l''unité du tarif.';
comment on column ligne_de_facture.montant_en_cents is 'Montant facturé, en cents.';
comment on column ligne_de_facture.montant_attendu is 'Montant attendu au tarif de l''entente, en cents, s''il en est un.';
comment on column ligne_de_facture.ecarts is 'Écarts de la ligne, séparés par des virgules (EcartDeFacture); vide si elle concorde.';
comment on table decision_sur_facture is 'Décision sur une facture de prestataire, une seule (critère 9.1) : approuvée ou contestée, motivée. En ajout seul.';
comment on column decision_sur_facture.facture_id is 'Facture décidée (facture_de_prestataire.identifiant).';
comment on column decision_sur_facture.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_facture.issue is 'APPROUVEE ou CONTESTEE.';
comment on column decision_sur_facture.motif is 'Motif de la décision; exigé pour contester, ou pour approuver malgré des écarts.';
comment on column decision_sur_facture.par is 'Compte qui a décidé.';
comment on column decision_sur_facture.le is 'Instant de la décision (UTC).';

--changeset telesoin:111-facturation-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 9.1 : tarifs, factures, lignes et décisions ne se réécrivent pas; seule la destruction de fin de contrat les efface (pièces comptables, conservées avec l'établissement).
create function facturation_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'La facturation des prestataires est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger tarif_d_entente_ajout_seul before update or delete on tarif_d_entente
    for each row execute function facturation_en_ajout_seul();
create trigger facture_de_prestataire_ajout_seul before update or delete on facture_de_prestataire
    for each row execute function facturation_en_ajout_seul();
create trigger ligne_de_facture_ajout_seul before update or delete on ligne_de_facture
    for each row execute function facturation_en_ajout_seul();
create trigger decision_sur_facture_ajout_seul before update or delete on decision_sur_facture
    for each row execute function facturation_en_ajout_seul();
