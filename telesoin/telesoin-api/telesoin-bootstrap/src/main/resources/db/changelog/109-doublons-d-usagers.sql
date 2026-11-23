--liquibase formatted sql

--changeset telesoin:109-doublons-d-usagers
--comment Critères 19.7 et 19.9 du Devis (ADR-0065) : doublons d'usagers signalés par l'index patient ou par un rapprochement, et leurs décisions — fusion, écart, annulation d'une fusion —, en ajout seul. Aucun dossier n'est effacé ni déplacé par une fusion.

create table doublon_d_usagers (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    conserve_id       uuid          not null,
    verse_id          uuid          not null,
    origine           varchar(16)   not null,
    message_id        uuid,
    signale_le        timestamp     not null,
    constraint ck_doublon_d_usagers_distincts check (conserve_id <> verse_id),
    constraint ck_doublon_d_usagers_origine check (origine in ('FUSION_A40', 'LIEN_A24', 'RAPPROCHEMENT'))
);
create index ix_doublon_d_usagers_signale on doublon_d_usagers (etablissement, signale_le);

create table decision_sur_doublon (
    doublon_id     uuid          not null references doublon_d_usagers (identifiant),
    rang           integer       not null,
    etablissement  varchar(32)   not null,
    conserve_id    uuid          not null,
    verse_id       uuid          not null,
    etat           varchar(16)   not null,
    motif          varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    primary key (doublon_id, rang),
    constraint ck_decision_sur_doublon_etat check (etat in ('FUSIONNE', 'ECARTE', 'ANNULE'))
);

comment on table doublon_d_usagers is 'Deux dossiers d''usagers qui pourraient être la même personne (critère 19.7, ADR-0065), signalés par l''index patient (A40, A24) ou par un rapprochement contradictoire; à décider par une personne. En ajout seul.';
comment on column doublon_d_usagers.identifiant is 'Identifiant du doublon.';
comment on column doublon_d_usagers.etablissement is 'Établissement propriétaire de la donnée.';
comment on column doublon_d_usagers.conserve_id is 'Dossier conservé (usager.identifiant) : le survivant d''une fusion A40.';
comment on column doublon_d_usagers.verse_id is 'Dossier versé dans le conservé (usager.identifiant).';
comment on column doublon_d_usagers.origine is 'FUSION_A40, LIEN_A24 ou RAPPROCHEMENT.';
comment on column doublon_d_usagers.message_id is 'Message d''interface qui l''a signalé (message_d_interface.identifiant), s''il y a lieu.';
comment on column doublon_d_usagers.signale_le is 'Instant du signalement (UTC).';
comment on table decision_sur_doublon is 'Décisions sur un doublon d''usagers, en ajout seul : FUSIONNE, ECARTE (deux personnes) ou ANNULE (fusion annulée); l''état du doublon est celui de la dernière.';
comment on column decision_sur_doublon.doublon_id is 'Doublon décidé (doublon_d_usagers.identifiant).';
comment on column decision_sur_doublon.rang is 'Rang de la décision, à partir de 1.';
comment on column decision_sur_doublon.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_doublon.conserve_id is 'Dossier conservé, repris pour la destruction par usager.';
comment on column decision_sur_doublon.verse_id is 'Dossier versé, repris pour la destruction par usager.';
comment on column decision_sur_doublon.etat is 'FUSIONNE, ECARTE ou ANNULE.';
comment on column decision_sur_doublon.motif is 'Motif de la décision, exigé.';
comment on column decision_sur_doublon.par is 'Compte qui a décidé, ou systeme:index-patient pour une déliaison A37.';
comment on column decision_sur_doublon.le is 'Instant de la décision (UTC).';

--changeset telesoin:109-doublons-d-usagers-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 19.7 : un doublon et ses décisions ne se réécrivent pas; la destruction de fin de contrat, ou celle de l'un des deux usagers, les efface.
create function doublons_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.conserve_id)
            or destruction_d_usager_en_cours(old.etablissement, old.verse_id)) then
        return old;
    end if;
    raise exception 'Les doublons d''usagers sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger doublon_d_usagers_ajout_seul before update or delete on doublon_d_usagers
    for each row execute function doublons_en_ajout_seul();
create trigger decision_sur_doublon_ajout_seul before update or delete on decision_sur_doublon
    for each row execute function doublons_en_ajout_seul();
