--liquibase formatted sql

--changeset telesoin:216-cibles-des-indicateurs-d-attente
--comment Addenda 1, Q33 (critères 2.3, 2.5 et 11.2 du Devis, ADR-0175) : cibles de Santé Québec applicables au SAD — usagers en attente d'un premier service et durée de l'attente —, fixées par l'établissement, versionnées en ajout seul.
--
-- Une ligne par version déclarée : une nouvelle version, plus récente, l'emporte sur les jours qu'elle couvre; rien ne
-- se réécrit. Aucune cible n'est semée : Santé Québec les fixe, l'établissement les déclare. Une version sans valeur
-- dit que la cible reste à fixer. La table ne nomme aucun usager : l'export complet l'emporte, seule la destruction de
-- fin de contrat l'efface.
create table cible_indicateur (
    identifiant           uuid          primary key,
    etablissement         varchar(32)   not null references etablissement (code),
    indicateur            varchar(32)   not null,
    statistique           varchar(16)   not null,
    niveau                varchar(16)   not null,
    valeur_referentiel_id uuid          references valeur_referentiel (id),
    valeur                numeric(6, 1),
    valide_du             date          not null,
    valide_au             date,
    source                varchar(200),
    declaree_par          varchar(128)  not null,
    declaree_le           timestamp     not null,
    constraint ck_cible_indicateur_indicateur check (indicateur in ('USAGERS_EN_ATTENTE', 'DUREE_DE_L_ATTENTE')),
    constraint ck_cible_indicateur_statistique check (
        (indicateur = 'USAGERS_EN_ATTENTE' and statistique = 'NOMBRE')
        or (indicateur = 'DUREE_DE_L_ATTENTE' and statistique in ('MOYENNE', 'MEDIANE', 'PERCENTILE_90'))),
    constraint ck_cible_indicateur_niveau check (niveau in ('ETABLISSEMENT', 'PROGRAMME', 'SERVICE', 'PRIORITE')),
    constraint ck_cible_indicateur_portee check ((niveau = 'ETABLISSEMENT') = (valeur_referentiel_id is null)),
    constraint ck_cible_indicateur_valeur check (valeur is null or valeur >= 0),
    constraint ck_cible_indicateur_validite check (valide_au is null or valide_au >= valide_du)
);
create index ix_cible_indicateur_etablissement on cible_indicateur (etablissement, indicateur, niveau);

comment on table cible_indicateur is 'Version d''une cible de Santé Québec applicable au SAD, fixée par l''établissement (addenda 1, Q33; ADR-0175) : usagers en attente d''un premier service, durée de l''attente; en ajout seul.';
comment on column cible_indicateur.identifiant is 'Identifiant de la version.';
comment on column cible_indicateur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column cible_indicateur.indicateur is 'Indicateur ciblé : USAGERS_EN_ATTENTE (usagers) ou DUREE_DE_L_ATTENTE (jours).';
comment on column cible_indicateur.statistique is 'Statistique comparée à la cible : NOMBRE pour les usagers; MOYENNE, MEDIANE ou PERCENTILE_90 pour la durée.';
comment on column cible_indicateur.niveau is 'Portée de la cible : ETABLISSEMENT, PROGRAMME, SERVICE (sa liste d''attente) ou PRIORITE.';
comment on column cible_indicateur.valeur_referentiel_id is 'Programme-service, service ou priorité visé (valeur_referentiel.id); NULL pour l''établissement entier.';
comment on column cible_indicateur.valeur is 'Cible dans l''unité de l''indicateur, une décimale au plus; NULL : à fixer par l''établissement.';
comment on column cible_indicateur.valide_du is 'Premier jour où la version vaut.';
comment on column cible_indicateur.valide_au is 'Dernier jour où la version vaut; NULL : jusqu''à une version plus récente.';
comment on column cible_indicateur.source is 'D''où vient la cible (entente de gestion, communication de Santé Québec…); NULL si non précisée.';
comment on column cible_indicateur.declaree_par is 'Compte qui a déclaré la version.';
comment on column cible_indicateur.declaree_le is 'Instant de la déclaration (UTC); entre deux versions qui couvrent un même jour, la plus récente l''emporte.';

--changeset telesoin:216-cibles-des-indicateurs-d-attente-postgres dbms:postgresql splitStatements:false
--comment Addenda 1, Q33 : cibles en ajout seul, imposé par la base; seule la destruction de fin de contrat (FONC-S07) les efface — aucune ne nomme un usager. Cloisonnées par établissement (ADR-0090).
create function cible_indicateur_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Une cible est en ajout seul : on déclare une nouvelle version, on ne réécrit pas l''ancienne (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger cible_indicateur_ajout_seul before update or delete on cible_indicateur
    for each row execute function cible_indicateur_en_ajout_seul();
create trigger cible_indicateur_sans_troncature before truncate on cible_indicateur
    for each statement execute function cible_indicateur_en_ajout_seul();
select telesoin_cloisonner('cible_indicateur');
