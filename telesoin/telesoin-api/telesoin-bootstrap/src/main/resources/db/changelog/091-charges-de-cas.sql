--liquibase formatted sql

--changeset telesoin:091-charges-de-cas
--comment Lot E4 (critère 5.10 du Devis, ADR-0045) : attributions datées d'un usager à un intervenant, et leur fin; en ajout seul.
--
-- Une attribution confie un usager à un intervenant, dans un rôle auprès de lui (référentiel
-- role-aupres-de-l-usager : intervenant pivot, professionnel au dossier…), à compter d'une date. Elle ne
-- se modifie pas : elle se termine, par une ligne de fin datée et motivée. L'historique de la charge de
-- cas est donc la suite de ces lignes, et la charge d'un jour se lit sur les attributions actives ce
-- jour-là.
--
-- L'intervenant est désigné par son compte (compte_utilisateur.identifiant), comme aux horaires (080) et à
-- la planification (086). L'usager n'est qu'un identifiant, sans clé étrangère, comme aux plans (077) :
-- le module des charges ne lit pas les tables du registre des usagers.
--
-- Chaque table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de
-- contrat et la destruction ciblée d'un usager l'effacent sans classement particulier
-- (PerimetreDeLExport, PerimetreDeLaDestruction). Aucune attribution n'est inventée.

create table attribution_de_cas (
    identifiant    uuid         primary key,
    etablissement  varchar(32)  not null references etablissement (code),
    usager_id      uuid         not null,
    intervenant    varchar(128) not null,
    role_valeur_id uuid         not null references valeur_referentiel (id),
    debut          date         not null,
    attribuee_par  varchar(128) not null,
    attribuee_a    timestamp    not null
);
-- La charge se lit par intervenant; l'historique, par usager.
create index ix_attribution_de_cas_intervenant on attribution_de_cas (etablissement, intervenant);
create index ix_attribution_de_cas_usager on attribution_de_cas (etablissement, usager_id);

create table fin_attribution_de_cas (
    identifiant    uuid         primary key,
    attribution_id uuid         not null references attribution_de_cas (identifiant),
    etablissement  varchar(32)  not null references etablissement (code),
    usager_id      uuid         not null,
    fin            date         not null,
    motif          varchar(500) not null,
    terminee_par   varchar(128) not null,
    terminee_a     timestamp    not null,
    constraint uq_fin_attribution_de_cas unique (attribution_id)
);

comment on table attribution_de_cas is 'Attribution datée d''un usager à un intervenant dans un rôle auprès de lui (critère 5.10 du Devis, ADR-0045); en ajout seul.';
comment on column attribution_de_cas.identifiant is 'Identifiant de l''attribution.';
comment on column attribution_de_cas.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column attribution_de_cas.usager_id is 'Usager attribué (usager.identifiant), sans clé étrangère.';
comment on column attribution_de_cas.intervenant is 'Intervenant à qui l''usager est attribué (compte_utilisateur.identifiant).';
comment on column attribution_de_cas.role_valeur_id is 'Rôle de l''intervenant auprès de l''usager (valeur_referentiel.id, type role-aupres-de-l-usager).';
comment on column attribution_de_cas.debut is 'Premier jour de l''attribution, au calendrier de l''établissement.';
comment on column attribution_de_cas.attribuee_par is 'Compte qui a attribué.';
comment on column attribution_de_cas.attribuee_a is 'Instant de l''attribution (UTC).';

comment on table fin_attribution_de_cas is 'Fin datée et motivée d''une attribution de cas (critère 5.10); une seule par attribution, en ajout seul.';
comment on column fin_attribution_de_cas.identifiant is 'Identifiant de la fin.';
comment on column fin_attribution_de_cas.attribution_id is 'Attribution terminée (attribution_de_cas.identifiant).';
comment on column fin_attribution_de_cas.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fin_attribution_de_cas.usager_id is 'Usager de l''attribution (usager.identifiant), sans clé étrangère.';
comment on column fin_attribution_de_cas.fin is 'Jour à compter duquel l''attribution ne vaut plus, au calendrier de l''établissement.';
comment on column fin_attribution_de_cas.motif is 'Motif de la fin (départ, réorientation, erreur d''attribution…).';
comment on column fin_attribution_de_cas.terminee_par is 'Compte qui a terminé l''attribution.';
comment on column fin_attribution_de_cas.terminee_a is 'Instant de la fin (UTC).';

--changeset telesoin:091-charges-de-cas-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 5.10 : attributions de cas et leurs fins en ajout seul; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
--
-- Changer d'intervenant, c'est terminer une attribution et en ajouter une autre : l'historique de la
-- charge de cas ne se réécrit pas. La destruction de fin de contrat les efface, et la destruction ciblée
-- d'un usager les lignes qui le nomment.
create function charges_de_cas_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Une attribution de cas et sa fin sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger attribution_de_cas_ajout_seul before update or delete on attribution_de_cas
    for each row execute function charges_de_cas_en_ajout_seul();
create trigger attribution_de_cas_sans_troncature before truncate on attribution_de_cas
    for each statement execute function charges_de_cas_en_ajout_seul();
create trigger fin_attribution_de_cas_ajout_seul before update or delete on fin_attribution_de_cas
    for each row execute function charges_de_cas_en_ajout_seul();
create trigger fin_attribution_de_cas_sans_troncature before truncate on fin_attribution_de_cas
    for each statement execute function charges_de_cas_en_ajout_seul();

comment on function charges_de_cas_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des attributions de cas et de leurs fins (critère 5.10), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
