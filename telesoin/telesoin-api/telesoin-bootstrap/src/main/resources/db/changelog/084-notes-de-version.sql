--liquibase formatted sql

--changeset telesoin:084-notes-de-version
--comment Devis 15.3 (ADR-0038) : notes de version rédigées par l'exploitation et publiées avant la date d'effet de la mise à jour, avec leurs rubriques par public.
--
-- Une note de version annonce une mise à jour de la plateforme, commune à tous les établissements :
-- les tables ne portent donc pas d'établissement. L'export complet emporte les notes publiées comme
-- données communes (PerimetreDeLExport); les brouillons, documents de travail de l'exploitation, n'en
-- sont pas. Aucune note n'est insérée ici : la plateforme n'invente aucune annonce.

create table note_de_version (
    identifiant           uuid          primary key,
    numero_de_version     varchar(40)   not null,
    titre                 varchar(200)  not null,
    publication_prevue_le date          not null,
    date_d_effet          date          not null,
    etat                  varchar(16)   not null,
    redigee_par           varchar(128)  not null,
    redigee_a             timestamp     not null,
    publiee_par           varchar(128),
    publiee_a             timestamp,
    constraint uq_note_de_version_numero unique (numero_de_version),
    constraint ck_note_de_version_etat check (etat in ('BROUILLON', 'PUBLIEE')),
    constraint ck_note_de_version_dates check (publication_prevue_le < date_d_effet),
    constraint ck_note_de_version_publication check (
        (etat = 'BROUILLON' and publiee_par is null and publiee_a is null)
        or (etat = 'PUBLIEE' and publiee_par is not null and publiee_a is not null))
);

comment on table note_de_version is 'Note de version (Devis 15.3) : documentation d''une mise à jour de la plateforme, publiée avant sa date d''effet en production et lisible dans l''écran Nouveautés; commune à tous les établissements.';
comment on column note_de_version.identifiant is 'Identifiant de la note.';
comment on column note_de_version.numero_de_version is 'Numéro de la version annoncée; une seule note par version.';
comment on column note_de_version.titre is 'Titre de la note.';
comment on column note_de_version.publication_prevue_le is 'Jour, au calendrier de la plateforme, à partir duquel la note publiée paraît dans l''écran Nouveautés; strictement avant la date d''effet.';
comment on column note_de_version.date_d_effet is 'Jour du déploiement de la mise à jour en production.';
comment on column note_de_version.etat is 'BROUILLON (modifiable, invisible) ou PUBLIEE (figée, lisible à partir de sa date de publication).';
comment on column note_de_version.redigee_par is 'Compte d''exploitation qui a rédigé la note.';
comment on column note_de_version.redigee_a is 'Rédaction de la note (UTC).';
comment on column note_de_version.publiee_par is 'Compte d''exploitation qui a publié la note; NULL pour un brouillon.';
comment on column note_de_version.publiee_a is 'Publication de la note (UTC); NULL pour un brouillon.';

create table note_de_version_element (
    note         uuid           not null references note_de_version (identifiant),
    rang         integer        not null,
    rubrique     varchar(24)    not null,
    public_vise  varchar(16)    not null,
    texte        varchar(1000)  not null,
    constraint pk_note_de_version_element primary key (note, rang),
    constraint ck_note_de_version_element_rang check (rang between 1 and 100),
    constraint ck_note_de_version_element_rubrique check (rubrique in
        ('NOUVEAUTE', 'MODIFICATION', 'IMPACT_CONNU', 'ACTION_ATTENDUE')),
    constraint ck_note_de_version_element_public check (public_vise in ('UTILISATEURS', 'ADMINISTRATEURS'))
);

comment on table note_de_version_element is 'Élément d''une note de version (Devis 15.3) : une nouveauté, une modification, un impact connu ou une action attendue, adressé à un public.';
comment on column note_de_version_element.note is 'Note de version (note_de_version.identifiant).';
comment on column note_de_version_element.rang is 'Rang de l''élément dans la note, à partir de 1.';
comment on column note_de_version_element.rubrique is 'NOUVEAUTE, MODIFICATION, IMPACT_CONNU ou ACTION_ATTENDUE.';
comment on column note_de_version_element.public_vise is 'Public à qui l''élément s''adresse : UTILISATEURS ou ADMINISTRATEURS.';
comment on column note_de_version_element.texte is 'Texte de l''élément, en français.';

--changeset telesoin:084-notes-de-version-figees-postgres dbms:postgresql splitStatements:false
--comment Devis 15.3 (ADR-0038) : une note publiée est figée; ni elle ni ses éléments ne se modifient ou ne se retirent.
create function note_de_version_figee() returns trigger language plpgsql as $$
begin
    if tg_op = 'TRUNCATE' then
        raise exception 'Les notes de version ne se tronquent pas (%).', tg_table_name;
    end if;
    if tg_table_name = 'note_de_version' then
        if old.etat = 'PUBLIEE' then
            raise exception 'La note de version % est publiée : % refusé.', old.numero_de_version, tg_op;
        end if;
        if tg_op = 'DELETE' then
            return old;
        end if;
        return new;
    end if;
    if tg_op <> 'INSERT' then
        if exists (select 1 from note_de_version n where n.identifiant = old.note and n.etat = 'PUBLIEE') then
            raise exception 'Les éléments d''une note de version publiée sont figés : % refusé.', tg_op;
        end if;
    end if;
    if tg_op = 'DELETE' then
        return old;
    end if;
    if exists (select 1 from note_de_version n where n.identifiant = new.note and n.etat = 'PUBLIEE') then
        raise exception 'Les éléments d''une note de version publiée sont figés : % refusé.', tg_op;
    end if;
    return new;
end;
$$;

comment on function note_de_version_figee() is 'Refuse toute modification ou suppression d''une note de version publiée et de ses éléments, et toute troncature (Devis 15.3, ADR-0038).';

create trigger note_de_version_figee before update or delete on note_de_version
    for each row execute function note_de_version_figee();
create trigger note_de_version_sans_troncature before truncate on note_de_version
    for each statement execute function note_de_version_figee();
create trigger note_de_version_element_figee before insert or update or delete on note_de_version_element
    for each row execute function note_de_version_figee();
create trigger note_de_version_element_sans_troncature before truncate on note_de_version_element
    for each statement execute function note_de_version_figee();
