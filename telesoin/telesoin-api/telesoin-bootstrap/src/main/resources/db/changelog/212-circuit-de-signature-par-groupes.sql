--liquibase formatted sql

--changeset telesoin:212-circuit-de-signature-par-groupes
--comment Addenda 1, Q18 et Q25 (critères 4.8 et 4.2 du Devis, ADR-0173) : matrice des signatures de l'établissement — par type de document et par type de plan, un circuit de N étapes ordonnées, chacune confiée à un groupe (rôle ou équipe) avec le nombre de signatures qu'elle attend; reprise des règles existantes en circuits équivalents.
--
-- La règle (087) devient une case de la matrice : elle se décline par type de plan (« * » : tout le type), et ses
-- étapes sont des lignes de etape_de_regle_de_signature. Les colonnes role_cosignataire et role_approbateur restent
-- pour l'histoire (ajout seul) mais ne sont plus écrites : la reprise ci-dessous en fait des étapes — cosignature au
-- rang 1, approbation au rang suivant, une signature chacune —, ce qui est exactement ce qu'elles exigeaient.
--
-- Un document signé fige le circuit de sa règle dans etape_de_document_signe, comme il figeait les deux rôles; la
-- même reprise s'y applique, si bien qu'un circuit commencé avant la migration se poursuit sans changement.
--
-- Un acte porte désormais son ordre dans le dossier (0 : la signature de l'auteur, puis 1, 2…). La clé (document,
-- ordre) remplace la clé (document, étape) : une étape peut recevoir plusieurs signatures, et deux décisions
-- concurrentes prennent le même ordre, la seconde échouant comme avant. Les actes d'avant la migration gardent un
-- ordre vide : leur suite se relit par l'étape et l'instant, et tout acte nouveau porte son ordre.
alter table regle_de_signature add column declinaison varchar(40) default '*' not null;
alter table regle_de_signature drop constraint uq_regle_de_signature_rang;
alter table regle_de_signature add constraint uq_regle_de_signature_rang
    unique (etablissement, type_document, declinaison, version);
comment on column regle_de_signature.declinaison is 'Déclinaison du type de document à laquelle la version s''applique : identifiant de la valeur du référentiel type-de-plan pour une version de plan (PI, PSI, PTI…); « * » pour tout le type (ADR-0173).';
comment on column regle_de_signature.role_cosignataire is 'Avant la matrice (ADR-0173) : rôle de la cosignature. Repris en étape de rang 1 par la migration 212; plus écrit depuis.';
comment on column regle_de_signature.role_approbateur is 'Avant la matrice (ADR-0173) : rôle de l''approbation. Repris en étape par la migration 212; plus écrit depuis.';

create table etape_de_regle_de_signature (
    regle               uuid        not null references regle_de_signature (identifiant),
    etablissement       varchar(32) not null references etablissement (code),
    rang                integer     not null,
    nature              varchar(16) not null,
    groupe_nature       varchar(8)  not null,
    groupe              varchar(40) not null,
    signatures_requises integer     not null,
    constraint pk_etape_de_regle_de_signature primary key (regle, rang),
    constraint ck_etape_de_regle_de_signature_rang check (rang between 1 and 10),
    constraint ck_etape_de_regle_de_signature_nature check (nature in ('COSIGNATURE', 'APPROBATION')),
    constraint ck_etape_de_regle_de_signature_groupe check (groupe_nature in ('ROLE', 'EQUIPE')),
    constraint ck_etape_de_regle_de_signature_nombre check (signatures_requises between 1 and 10)
);

comment on table etape_de_regle_de_signature is 'Étapes du circuit d''une version de règle de signature (addenda 1 Q25, ADR-0173) : dans l''ordre de leur rang, chacune confiée à un rôle ou à une équipe, avec le nombre de signatures distinctes attendues; en ajout seul.';
comment on column etape_de_regle_de_signature.regle is 'Version de la règle (regle_de_signature.identifiant).';
comment on column etape_de_regle_de_signature.etablissement is 'Établissement de la règle (etablissement.code).';
comment on column etape_de_regle_de_signature.rang is 'Rang de l''étape dans le circuit, de 1 à 10 : une étape ne s''ouvre que lorsque la précédente est complète.';
comment on column etape_de_regle_de_signature.nature is 'COSIGNATURE ou APPROBATION.';
comment on column etape_de_regle_de_signature.groupe_nature is 'ROLE (rôle d''établissement) ou EQUIPE (équipe de la structure organisationnelle).';
comment on column etape_de_regle_de_signature.groupe is 'Code du rôle, ou identifiant de l''équipe, à qui l''étape est confiée.';
comment on column etape_de_regle_de_signature.signatures_requises is 'Nombre de personnes distinctes du groupe qui doivent signer l''étape, de 1 à 10.';

insert into etape_de_regle_de_signature (regle, etablissement, rang, nature, groupe_nature, groupe, signatures_requises)
select identifiant, etablissement, 1, 'COSIGNATURE', 'ROLE', role_cosignataire, 1
from regle_de_signature where role_cosignataire is not null;
insert into etape_de_regle_de_signature (regle, etablissement, rang, nature, groupe_nature, groupe, signatures_requises)
select identifiant, etablissement, case when role_cosignataire is null then 1 else 2 end, 'APPROBATION', 'ROLE',
       role_approbateur, 1
from regle_de_signature where role_approbateur is not null;

create table etape_de_document_signe (
    document_signe      uuid        not null references document_signe (identifiant),
    etablissement       varchar(32) not null references etablissement (code),
    usager_id           uuid        not null,
    rang                integer     not null,
    nature              varchar(16) not null,
    groupe_nature       varchar(8)  not null,
    groupe              varchar(40) not null,
    signatures_requises integer     not null,
    constraint pk_etape_de_document_signe primary key (document_signe, rang),
    constraint ck_etape_de_document_signe_rang check (rang between 1 and 10),
    constraint ck_etape_de_document_signe_nature check (nature in ('COSIGNATURE', 'APPROBATION')),
    constraint ck_etape_de_document_signe_groupe check (groupe_nature in ('ROLE', 'EQUIPE')),
    constraint ck_etape_de_document_signe_nombre check (signatures_requises between 1 and 10)
);
create index ix_etape_de_document_signe_usager on etape_de_document_signe (etablissement, usager_id);

comment on table etape_de_document_signe is 'Circuit figé à la signature d''un document (ADR-0173) : les étapes de la règle en vigueur ce jour-là, telles qu''elles étaient; une règle publiée après coup ne les change pas; en ajout seul.';
comment on column etape_de_document_signe.document_signe is 'Dossier de signature (document_signe.identifiant).';
comment on column etape_de_document_signe.etablissement is 'Établissement du document (etablissement.code).';
comment on column etape_de_document_signe.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère) : part avec lui à sa destruction.';
comment on column etape_de_document_signe.rang is 'Rang de l''étape dans le circuit, de 1 à 10.';
comment on column etape_de_document_signe.nature is 'COSIGNATURE ou APPROBATION.';
comment on column etape_de_document_signe.groupe_nature is 'ROLE ou EQUIPE.';
comment on column etape_de_document_signe.groupe is 'Code du rôle, ou identifiant de l''équipe, à qui l''étape revient.';
comment on column etape_de_document_signe.signatures_requises is 'Nombre de personnes distinctes du groupe qui doivent signer l''étape.';

insert into etape_de_document_signe (document_signe, etablissement, usager_id, rang, nature, groupe_nature, groupe,
                                     signatures_requises)
select identifiant, etablissement, usager_id, 1, 'COSIGNATURE', 'ROLE', role_cosignataire, 1
from document_signe where role_cosignataire is not null;
insert into etape_de_document_signe (document_signe, etablissement, usager_id, rang, nature, groupe_nature, groupe,
                                     signatures_requises)
select identifiant, etablissement, usager_id, case when role_cosignataire is null then 1 else 2 end, 'APPROBATION',
       'ROLE', role_approbateur, 1
from document_signe where role_approbateur is not null;

comment on column document_signe.regle_version is 'Rang de la règle en vigueur à la signature, dans sa déclinaison; 0 si aucune n''était publiée.';
comment on column document_signe.role_cosignataire is 'Avant la matrice (ADR-0173) : rôle de la cosignature figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.';
comment on column document_signe.role_approbateur is 'Avant la matrice (ADR-0173) : rôle de l''approbation figé. Repris dans etape_de_document_signe par la migration 212; plus écrit depuis.';

alter table acte_de_signature add column ordre integer;
alter table acte_de_signature drop constraint uq_acte_de_signature_etape;
alter table acte_de_signature add constraint uq_acte_de_signature_ordre unique (document_signe, ordre);
alter table acte_de_signature add constraint ck_acte_de_signature_ordre check (ordre is null or ordre >= 0);
comment on column acte_de_signature.ordre is 'Ordre de l''acte dans son dossier (0 : signature de l''auteur, puis 1, 2…) : une seule décision par ordre, ce qui tranche deux décisions concurrentes (ADR-0173). Vide pour les actes d''avant la migration 212.';
comment on column acte_de_signature.etape is 'SIGNATURE, COSIGNATURE ou APPROBATION : la nature de l''acte; son étape du circuit se déduit de l''ordre.';

--changeset telesoin:212-circuit-de-signature-par-groupes-postgres dbms:postgresql splitStatements:false
--comment ADR-0173 : étapes des règles et des documents signés en ajout seul, comme les règles et les actes (087); cloisonnées par établissement (ADR-0090).
--
-- La fonction d'ajout seul de 087 lit usager_id sur toute table qui n'est pas une règle : les étapes d'une règle,
-- qui ne nomment personne, rejoignent l'exception.
create or replace function signatures_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
        -- Les règles et leurs étapes n'ont pas de colonne usager_id : l'expression qui la lit n'est atteinte que
        -- pour les tables qui en ont une.
        if tg_table_name not in ('regle_de_signature', 'etape_de_regle_de_signature') then
            if destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
                return old;
            end if;
        end if;
    end if;
    raise exception 'Les signatures et leurs règles sont en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger etape_de_regle_de_signature_ajout_seul before update or delete on etape_de_regle_de_signature
    for each row execute function signatures_en_ajout_seul();
create trigger etape_de_regle_de_signature_sans_troncature before truncate on etape_de_regle_de_signature
    for each statement execute function signatures_en_ajout_seul();
create trigger etape_de_document_signe_ajout_seul before update or delete on etape_de_document_signe
    for each row execute function signatures_en_ajout_seul();
create trigger etape_de_document_signe_sans_troncature before truncate on etape_de_document_signe
    for each statement execute function signatures_en_ajout_seul();
select telesoin_cloisonner('etape_de_regle_de_signature');
select telesoin_cloisonner('etape_de_document_signe');
