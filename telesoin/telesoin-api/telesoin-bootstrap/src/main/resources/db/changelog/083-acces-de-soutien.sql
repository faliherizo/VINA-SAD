--liquibase formatted sql

--changeset telesoin:083-acces-de-soutien
--comment Devis 16.7 (ADR-0037) : accès de soutien demandé par le soutien de la plateforme, autorisé par l'établissement, borné dans le temps, et actes faits sous lui.
--
-- Rien n'est semé : aucun accès n'existe sans demande, et aucun n'est ouvert sans approbation. Le
-- plafond de durée est un paramètre de l'établissement (module « plateforme »,
-- soutienDureeMaximaleHeures), non une colonne : il se lit au moment de la demande.
--
-- Tout est en ajout seul : une décision est une ligne de plus (approbation ou refus au rang 1,
-- révocation au rang 2), jamais une modification de la demande. L'expiration n'est écrite nulle part :
-- elle se calcule de l'échéance accordée. Chaque table porte l'établissement visé : l'export complet
-- l'emporte, la destruction de fin de contrat l'efface (seule exception au verrou).

create table acces_de_soutien (
    identifiant         uuid          primary key,
    etablissement       varchar(32)   not null references etablissement (code),
    demandeur           varchar(128)  not null,
    motif               varchar(1000) not null,
    reference_du_billet varchar(64)   not null,
    heures_demandees    integer       not null,
    demande_le          timestamp     not null,
    constraint ck_acces_de_soutien_heures check (heures_demandees >= 1)
);
create index ix_acces_de_soutien_etablissement on acces_de_soutien (etablissement, demande_le desc);

comment on table acces_de_soutien is 'Accès de soutien (Devis 16.7) : demande du soutien de la plateforme à un établissement, motivée, rattachée à un billet, bornée dans le temps; en ajout seul.';
comment on column acces_de_soutien.identifiant is 'Identifiant de l''accès.';
comment on column acces_de_soutien.etablissement is 'Établissement visé (etablissement.code), seul à pouvoir autoriser l''accès.';
comment on column acces_de_soutien.demandeur is 'Compte du soutien de la plateforme qui demande; seul à pouvoir utiliser l''accès.';
comment on column acces_de_soutien.motif is 'Motif de la demande.';
comment on column acces_de_soutien.reference_du_billet is 'Référence du billet de soutien qui justifie la demande.';
comment on column acces_de_soutien.heures_demandees is 'Durée demandée, en heures, au plus le plafond de l''établissement au moment de la demande.';
comment on column acces_de_soutien.demande_le is 'Demande (UTC).';

create table acces_de_soutien_portee (
    acces         uuid        not null references acces_de_soutien (identifiant),
    etablissement varchar(32) not null references etablissement (code),
    portee        varchar(16) not null,
    primary key (acces, portee),
    constraint ck_acces_de_soutien_portee check (portee in ('CONFIGURATION', 'JOURNAL'))
);

comment on table acces_de_soutien_portee is 'Portées d''un accès de soutien : ce qu''il permet de lire, dans une liste fermée; en ajout seul.';
comment on column acces_de_soutien_portee.acces is 'Accès de soutien (acces_de_soutien.identifiant).';
comment on column acces_de_soutien_portee.etablissement is 'Établissement visé (etablissement.code).';
comment on column acces_de_soutien_portee.portee is 'CONFIGURATION : paramètres en vigueur; JOURNAL : journal d''utilisation sans l''usager concerné.';

create table decision_sur_acces_de_soutien (
    acces         uuid          not null references acces_de_soutien (identifiant),
    rang          integer       not null,
    etablissement varchar(32)   not null references etablissement (code),
    nature        varchar(16)   not null,
    par           varchar(128)  not null,
    motif         varchar(1000),
    decidee_le    timestamp     not null,
    fin_accordee  timestamp,
    primary key (acces, rang),
    constraint ck_decision_sur_acces_de_soutien_rang check (
        (rang = 1 and nature in ('APPROBATION', 'REFUS')) or (rang = 2 and nature = 'REVOCATION')),
    constraint ck_decision_sur_acces_de_soutien_fin check (
        (nature = 'APPROBATION' and fin_accordee is not null and fin_accordee > decidee_le)
        or (nature <> 'APPROBATION' and fin_accordee is null and motif is not null))
);
create index ix_decision_sur_acces_de_soutien_etablissement on decision_sur_acces_de_soutien (etablissement);

comment on table decision_sur_acces_de_soutien is 'Décisions de l''établissement sur un accès de soutien : approbation ou refus (rang 1), puis révocation (rang 2); la clé interdit une seconde décision; en ajout seul.';
comment on column decision_sur_acces_de_soutien.acces is 'Accès décidé (acces_de_soutien.identifiant).';
comment on column decision_sur_acces_de_soutien.rang is '1 : approbation ou refus; 2 : révocation d''un accès approuvé.';
comment on column decision_sur_acces_de_soutien.etablissement is 'Établissement qui décide (etablissement.code), celui de l''accès.';
comment on column decision_sur_acces_de_soutien.nature is 'APPROBATION, REFUS ou REVOCATION.';
comment on column decision_sur_acces_de_soutien.par is 'Compte de l''administration de l''établissement qui décide; jamais le demandeur.';
comment on column decision_sur_acces_de_soutien.motif is 'Motif, obligatoire pour un refus ou une révocation.';
comment on column decision_sur_acces_de_soutien.decidee_le is 'Décision (UTC); pour une approbation, ouverture de l''accès; pour une révocation, sa fin.';
comment on column decision_sur_acces_de_soutien.fin_accordee is 'Échéance accordée par l''approbation (UTC); l''accès expire de lui-même à cet instant.';

create table acte_sous_acces_de_soutien (
    identifiant   uuid         primary key,
    acces         uuid         not null references acces_de_soutien (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    portee        varchar(16)  not null,
    auteur        varchar(128) not null,
    survenu_le    timestamp    not null,
    constraint ck_acte_sous_acces_de_soutien_portee check (portee in ('CONFIGURATION', 'JOURNAL'))
);
create index ix_acte_sous_acces_de_soutien_acces on acte_sous_acces_de_soutien (etablissement, acces, survenu_le desc);

comment on table acte_sous_acces_de_soutien is 'Lecture faite par le soutien sous un accès approuvé et en cours, rattachée à l''accès; aussi versée au journal d''utilisation de l''établissement; en ajout seul.';
comment on column acte_sous_acces_de_soutien.identifiant is 'Identifiant de l''acte.';
comment on column acte_sous_acces_de_soutien.acces is 'Accès qui a permis l''acte (acces_de_soutien.identifiant).';
comment on column acte_sous_acces_de_soutien.etablissement is 'Établissement lu (etablissement.code).';
comment on column acte_sous_acces_de_soutien.portee is 'Portée exercée : CONFIGURATION ou JOURNAL.';
comment on column acte_sous_acces_de_soutien.auteur is 'Compte du soutien qui a lu, le demandeur de l''accès.';
comment on column acte_sous_acces_de_soutien.survenu_le is 'Lecture (UTC).';

--changeset telesoin:083-acces-de-soutien-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Devis 16.7 (ADR-0037) : registres de l'accès de soutien en ajout seul, sauf la destruction de fin de contrat de leur établissement.
create function soutien_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
    end if;
    raise exception 'Les registres de l''accès de soutien sont en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

comment on function soutien_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des registres de l''accès de soutien (Devis 16.7), sauf la suppression par la destruction de fin de contrat de leur établissement (FONC-S07).';

create trigger acces_de_soutien_ajout_seul before update or delete on acces_de_soutien
    for each row execute function soutien_en_ajout_seul();
create trigger acces_de_soutien_sans_troncature before truncate on acces_de_soutien
    for each statement execute function soutien_en_ajout_seul();
create trigger acces_de_soutien_portee_ajout_seul before update or delete on acces_de_soutien_portee
    for each row execute function soutien_en_ajout_seul();
create trigger acces_de_soutien_portee_sans_troncature before truncate on acces_de_soutien_portee
    for each statement execute function soutien_en_ajout_seul();
create trigger decision_sur_acces_de_soutien_ajout_seul before update or delete on decision_sur_acces_de_soutien
    for each row execute function soutien_en_ajout_seul();
create trigger decision_sur_acces_de_soutien_sans_troncature before truncate on decision_sur_acces_de_soutien
    for each statement execute function soutien_en_ajout_seul();
create trigger acte_sous_acces_de_soutien_ajout_seul before update or delete on acte_sous_acces_de_soutien
    for each row execute function soutien_en_ajout_seul();
create trigger acte_sous_acces_de_soutien_sans_troncature before truncate on acte_sous_acces_de_soutien
    for each statement execute function soutien_en_ajout_seul();
