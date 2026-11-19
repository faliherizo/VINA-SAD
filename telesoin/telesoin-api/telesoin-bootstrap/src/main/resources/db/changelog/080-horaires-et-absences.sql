--liquibase formatted sql

--changeset telesoin:080-horaires-et-absences
--comment Lot E1 (critère 5.1 du Devis, ADR-0033) : horaires types datés des intervenants (quarts, pauses, secteurs), exceptions ponctuelles et absences, en ajout seul.
--
-- L'horaire type d'un intervenant est une suite de versions datées : on n'en modifie aucune, on en ajoute
-- une à compter d'une date d'effet qui n'est jamais passée (sans rétroactivité). Chaque version porte ses
-- quarts par jour de la semaine (heures locales de l'établissement; une fin qui précède le début termine
-- le quart le lendemain), leurs pauses, et les secteurs desservis — des codes de territoires (071).
-- Exceptions ponctuelles et absences s'ajoutent, puis reçoivent au plus leur annulation, motivée.
--
-- L'intervenant est désigné par son compte (compte_utilisateur.identifiant), comme au port d'attache
-- (071) : aucune clé étrangère vers le compte, aucune colonne d'usager. Chaque table porte
-- l'établissement : l'export complet l'emporte et la destruction de fin de contrat l'efface
-- (PerimetreDeLExport, PerimetreDeLaDestruction); la destruction ciblée d'un usager n'y trouve rien qui
-- le nomme. Rien d'existant n'est réécrit; aucun horaire ni aucune absence n'est inventé.

create table horaire_type (
    identifiant   uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    intervenant   varchar(128) not null,
    version       integer      not null,
    date_effet    date         not null,
    auteur        varchar(128) not null,
    consigne_a    timestamp    not null,
    constraint uq_horaire_type_version unique (etablissement, intervenant, version),
    constraint ck_horaire_type_version check (version >= 1)
);
create index ix_horaire_type_intervenant on horaire_type (etablissement, intervenant, date_effet);

create table horaire_type_quart (
    identifiant   uuid        primary key,
    horaire_id    uuid        not null references horaire_type (identifiant),
    etablissement varchar(32) not null,
    rang          integer     not null,
    jour          smallint    not null,
    debut         time        not null,
    fin           time        not null,
    constraint uq_horaire_type_quart_rang unique (horaire_id, rang),
    constraint ck_horaire_type_quart_jour check (jour between 1 and 7),
    constraint ck_horaire_type_quart_heures check (debut <> fin)
);

create table horaire_type_pause (
    identifiant   uuid        primary key,
    quart_id      uuid        not null references horaire_type_quart (identifiant),
    etablissement varchar(32) not null,
    rang          integer     not null,
    debut         time        not null,
    fin           time        not null,
    constraint uq_horaire_type_pause_rang unique (quart_id, rang),
    constraint ck_horaire_type_pause_heures check (debut <> fin)
);

create table horaire_type_secteur (
    identifiant     uuid        primary key,
    horaire_id      uuid        not null references horaire_type (identifiant),
    etablissement   varchar(32) not null,
    code_territoire varchar(64) not null,
    constraint uq_horaire_type_secteur unique (horaire_id, code_territoire)
);

create table horaire_exception (
    identifiant      uuid         primary key,
    etablissement    varchar(32)  not null references etablissement (code),
    intervenant      varchar(128) not null,
    date_visee       date         not null,
    motif            varchar(512) not null,
    auteur           varchar(128) not null,
    consigne_a       timestamp    not null,
    annulee_par      varchar(128),
    annulee_a        timestamp,
    motif_annulation varchar(512),
    constraint ck_horaire_exception_annulation check (
        (annulee_par is null and annulee_a is null and motif_annulation is null)
        or (annulee_par is not null and annulee_a is not null and motif_annulation is not null))
);
create index ix_horaire_exception_jour on horaire_exception (etablissement, intervenant, date_visee);

create table horaire_exception_plage (
    identifiant   uuid        primary key,
    exception_id  uuid        not null references horaire_exception (identifiant),
    etablissement varchar(32) not null,
    rang          integer     not null,
    debut         time        not null,
    fin           time        not null,
    constraint uq_horaire_exception_plage_rang unique (exception_id, rang),
    constraint ck_horaire_exception_plage_heures check (debut <> fin)
);

create table absence_intervenant (
    identifiant      uuid         primary key,
    etablissement    varchar(32)  not null references etablissement (code),
    intervenant      varchar(128) not null,
    type_valeur_id   uuid         not null references valeur_referentiel (id),
    debut            timestamp    not null,
    fin              timestamp    not null,
    motif            varchar(512),
    declaree_par     varchar(128) not null,
    declaree_a       timestamp    not null,
    annulee_par      varchar(128),
    annulee_a        timestamp,
    motif_annulation varchar(512),
    constraint ck_absence_intervenant_periode check (fin > debut),
    constraint ck_absence_intervenant_annulation check (
        (annulee_par is null and annulee_a is null and motif_annulation is null)
        or (annulee_par is not null and annulee_a is not null and motif_annulation is not null))
);
-- La disponibilité lit les absences d'un groupe d'intervenants qui touchent une fenêtre.
create index ix_absence_intervenant_periode on absence_intervenant (etablissement, intervenant, debut, fin);

comment on table horaire_type is 'Version datée de l''horaire type d''un intervenant (critère 5.1 du Devis, ADR-0033); en ajout seul.';
comment on column horaire_type.identifiant is 'Identifiant de la version.';
comment on column horaire_type.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column horaire_type.version is 'Numéro de la version pour cet intervenant, à partir de 1; à même date d''effet, la plus grande l''emporte.';
comment on column horaire_type.date_effet is 'Jour, au calendrier de l''établissement, à compter duquel la version s''applique; jamais antérieur au jour de son inscription.';
comment on column horaire_type.auteur is 'Compte qui a inscrit la version.';
comment on column horaire_type.consigne_a is 'Instant d''inscription de la version (UTC).';

comment on table horaire_type_quart is 'Quart de travail d''une version d''horaire type, par jour de la semaine (critère 5.1).';
comment on column horaire_type_quart.identifiant is 'Identifiant du quart.';
comment on column horaire_type_quart.horaire_id is 'Version d''horaire (horaire_type.identifiant).';
comment on column horaire_type_quart.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_quart.rang is 'Rang du quart dans la semaine, à partir de 1.';
comment on column horaire_type_quart.jour is 'Jour de la semaine où le quart commence (ISO 8601 : 1 = lundi, 7 = dimanche).';
comment on column horaire_type_quart.debut is 'Heure locale de début, au fuseau de l''établissement.';
comment on column horaire_type_quart.fin is 'Heure locale de fin; une fin antérieure au début, ou minuit, termine le quart le lendemain.';

comment on table horaire_type_pause is 'Pause dans un quart d''horaire type (critère 5.1); retirée de la disponibilité.';
comment on column horaire_type_pause.identifiant is 'Identifiant de la pause.';
comment on column horaire_type_pause.quart_id is 'Quart (horaire_type_quart.identifiant).';
comment on column horaire_type_pause.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_pause.rang is 'Rang de la pause dans le quart, à partir de 1.';
comment on column horaire_type_pause.debut is 'Heure locale de début de la pause.';
comment on column horaire_type_pause.fin is 'Heure locale de fin de la pause.';

comment on table horaire_type_secteur is 'Secteur desservi selon une version d''horaire type : un territoire de l''établissement (critère 5.1, ADR-0024).';
comment on column horaire_type_secteur.identifiant is 'Identifiant de la ligne.';
comment on column horaire_type_secteur.horaire_id is 'Version d''horaire (horaire_type.identifiant).';
comment on column horaire_type_secteur.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_type_secteur.code_territoire is 'Territoire desservi (territoire.code).';

comment on table horaire_exception is 'Exception ponctuelle à l''horaire type d''un intervenant pour un jour (critère 5.1); s''ajoute, puis reçoit au plus son annulation.';
comment on column horaire_exception.identifiant is 'Identifiant de l''exception.';
comment on column horaire_exception.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_exception.intervenant is 'Compte de l''intervenant (compte_utilisateur.identifiant).';
comment on column horaire_exception.date_visee is 'Jour visé, au calendrier de l''établissement; ses plages remplacent les quarts qui y commencent.';
comment on column horaire_exception.motif is 'Pourquoi l''horaire change ce jour-là.';
comment on column horaire_exception.auteur is 'Compte qui a prévu l''exception.';
comment on column horaire_exception.consigne_a is 'Instant d''inscription (UTC).';
comment on column horaire_exception.annulee_par is 'Compte qui a annulé l''exception; NULL tant qu''elle vaut.';
comment on column horaire_exception.annulee_a is 'Instant de l''annulation (UTC).';
comment on column horaire_exception.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';

comment on table horaire_exception_plage is 'Plage travaillée d''une exception d''horaire; aucune plage : jour non travaillé.';
comment on column horaire_exception_plage.identifiant is 'Identifiant de la plage.';
comment on column horaire_exception_plage.exception_id is 'Exception (horaire_exception.identifiant).';
comment on column horaire_exception_plage.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column horaire_exception_plage.rang is 'Rang de la plage dans la journée, à partir de 1.';
comment on column horaire_exception_plage.debut is 'Heure locale de début.';
comment on column horaire_exception_plage.fin is 'Heure locale de fin; une fin antérieure au début termine la plage le lendemain.';

comment on table absence_intervenant is 'Absence d''un intervenant sur une période (critère 5.1); s''ajoute, puis reçoit au plus son annulation.';
comment on column absence_intervenant.identifiant is 'Identifiant de l''absence.';
comment on column absence_intervenant.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column absence_intervenant.intervenant is 'Compte de l''intervenant absent (compte_utilisateur.identifiant).';
comment on column absence_intervenant.type_valeur_id is 'Type d''absence (valeur_referentiel.id, type type-d-absence).';
comment on column absence_intervenant.debut is 'Début de l''absence (UTC).';
comment on column absence_intervenant.fin is 'Fin de l''absence, exclue (UTC).';
comment on column absence_intervenant.motif is 'Précision facultative; NULL si aucune.';
comment on column absence_intervenant.declaree_par is 'Compte qui a déclaré l''absence : l''intervenant lui-même, ou qui gère son horaire.';
comment on column absence_intervenant.declaree_a is 'Instant de la déclaration (UTC).';
comment on column absence_intervenant.annulee_par is 'Compte qui a annulé l''absence; NULL tant qu''elle vaut.';
comment on column absence_intervenant.annulee_a is 'Instant de l''annulation (UTC).';
comment on column absence_intervenant.motif_annulation is 'Motif de l''annulation, obligatoire avec elle.';

--changeset telesoin:080-horaires-et-absences-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 5.1 : versions d'horaire, quarts, pauses, secteurs et plages d'exception en ajout seul; exception et absence annulées une fois; imposé par la base, seule la destruction de fin de contrat (FONC-S06) efface.
--
-- Aucune ligne de ces tables ne nomme un usager : seule la destruction de fin de contrat les efface. Une
-- exception ou une absence admet une seule mise à jour, l'inscription de son annulation, sans toucher à
-- rien de ce qui a été déclaré.
create function horaire_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Un horaire est en ajout seul : on inscrit une nouvelle version, on ne réécrit pas l''ancienne (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger horaire_type_ajout_seul before update or delete on horaire_type
    for each row execute function horaire_en_ajout_seul();
create trigger horaire_type_sans_troncature before truncate on horaire_type
    for each statement execute function horaire_en_ajout_seul();
create trigger horaire_type_quart_ajout_seul before update or delete on horaire_type_quart
    for each row execute function horaire_en_ajout_seul();
create trigger horaire_type_quart_sans_troncature before truncate on horaire_type_quart
    for each statement execute function horaire_en_ajout_seul();
create trigger horaire_type_pause_ajout_seul before update or delete on horaire_type_pause
    for each row execute function horaire_en_ajout_seul();
create trigger horaire_type_pause_sans_troncature before truncate on horaire_type_pause
    for each statement execute function horaire_en_ajout_seul();
create trigger horaire_type_secteur_ajout_seul before update or delete on horaire_type_secteur
    for each row execute function horaire_en_ajout_seul();
create trigger horaire_type_secteur_sans_troncature before truncate on horaire_type_secteur
    for each statement execute function horaire_en_ajout_seul();
create trigger horaire_exception_plage_ajout_seul before update or delete on horaire_exception_plage
    for each row execute function horaire_en_ajout_seul();
create trigger horaire_exception_plage_sans_troncature before truncate on horaire_exception_plage
    for each statement execute function horaire_en_ajout_seul();

create function annulation_inscrite_une_fois() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.annulee_a is null and new.annulee_a is not null
           and (to_jsonb(new) - 'annulee_par' - 'annulee_a' - 'motif_annulation')
               = (to_jsonb(old) - 'annulee_par' - 'annulee_a' - 'motif_annulation') then
            return new;
        end if;
    end if;
    raise exception 'Une absence ou une exception d''horaire reçoit une seule annulation, sans être réécrite ni supprimée : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger horaire_exception_annulation_unique before update or delete on horaire_exception
    for each row execute function annulation_inscrite_une_fois();
create trigger horaire_exception_sans_troncature before truncate on horaire_exception
    for each statement execute function annulation_inscrite_une_fois();
create trigger absence_intervenant_annulation_unique before update or delete on absence_intervenant
    for each row execute function annulation_inscrite_une_fois();
create trigger absence_intervenant_sans_troncature before truncate on absence_intervenant
    for each statement execute function annulation_inscrite_une_fois();

comment on function horaire_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des versions d''horaire type, de leurs quarts, pauses et secteurs, et des plages d''exception (critère 5.1), sauf la suppression par une destruction de fin de contrat en cours (FONC-S06).';
comment on function annulation_inscrite_une_fois() is 'N''admet sur une absence ou une exception d''horaire que l''inscription unique de son annulation (critère 5.1); la suppression seulement par une destruction de fin de contrat en cours.';
