--liquibase formatted sql

--changeset telesoin:142-sel-de-pseudonymisation-au-coffre
--comment Critère 16.10 du Devis (ADR-0101) : le sel de pseudonymisation des extractions, un par établissement, enveloppé par sa clé maîtresse au coffre et versionné; ses étapes s'inscrivent au registre des clés.
--
-- La table ne contient que l'enveloppe : le sel ne se lit qu'au coffre. Un renouvellement ajoute une version, sans
-- réécrire les précédentes : les pseudonymes déjà remis gardent la leur, et chaque extraction dit sous laquelle elle
-- est calculée. Rien n'est semé : la première version naît à la première extraction.
create table sel_de_pseudonymisation (
    etablissement  varchar(32)   not null references etablissement (code),
    version        integer       not null,
    version_de_cle varchar(500)  not null,
    sel_enveloppe  bytea         not null,
    cree_par       varchar(128)  not null,
    cree_a         timestamp     not null,
    constraint pk_sel_de_pseudonymisation primary key (etablissement, version),
    constraint ck_sel_de_pseudonymisation_version check (version >= 1)
);

comment on table sel_de_pseudonymisation is 'Versions du sel de pseudonymisation des extractions de chaque établissement (critère 16.10, ADR-0101), enveloppées par la clé maîtresse au coffre; en ajout seul. Détruite la clé maîtresse, elles sont illisibles.';
comment on column sel_de_pseudonymisation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column sel_de_pseudonymisation.version is 'Version du sel, à partir de 1; portée par chaque pseudonyme extrait.';
comment on column sel_de_pseudonymisation.version_de_cle is 'Version de la clé maîtresse au coffre qui enveloppe ce sel.';
comment on column sel_de_pseudonymisation.sel_enveloppe is 'Sel chiffré par la clé maîtresse (enveloppe); jamais le sel en clair.';
comment on column sel_de_pseudonymisation.cree_par is 'Compte qui a créé la version, ou « systeme » pour la première.';
comment on column sel_de_pseudonymisation.cree_a is 'Instant de la création (UTC).';

alter table registre_des_cles drop constraint ck_registre_des_cles_nature;
alter table registre_des_cles add constraint ck_registre_des_cles_nature check (nature in (
    'GENEREE', 'PIVOTEE', 'DETRUITE', 'SEL_GENERE', 'SEL_RENOUVELE'));
comment on column registre_des_cles.nature is 'GENEREE (premier chiffrement), PIVOTEE (rotation), DETRUITE (effacement cryptographique de fin de contrat), SEL_GENERE ou SEL_RENOUVELE (versions du sel de pseudonymisation, ADR-0101).';

--changeset telesoin:142-sel-de-pseudonymisation-au-coffre-postgres dbms:postgresql splitStatements:false
--comment Critère 16.10 : les versions du sel sont en ajout seul, imposé par la base; seule la destruction de fin de contrat les efface.
create function sels_de_pseudonymisation_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les versions du sel de pseudonymisation sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

comment on function sels_de_pseudonymisation_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des versions du sel de pseudonymisation (ADR-0101), sauf la suppression par une destruction de fin de contrat en cours.';

create trigger sel_de_pseudonymisation_ajout_seul before update or delete on sel_de_pseudonymisation
    for each row execute function sels_de_pseudonymisation_en_ajout_seul();
create trigger sel_de_pseudonymisation_sans_troncature before truncate on sel_de_pseudonymisation
    for each statement execute function sels_de_pseudonymisation_en_ajout_seul();

-- Cloisonnement par établissement (ADR-0090).
select telesoin_cloisonner('sel_de_pseudonymisation');
