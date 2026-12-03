--liquibase formatted sql

--changeset telesoin:241-motif-des-deplacements
--comment US-585, suite (critères 5.3 et 5.5 du Devis, ADR-0184) : un déplacement d'occurrence se consigne avec le motif et la gravité des conflits qu'il accepte ou lève par dérogation, comme une assignation; deux tables en ajout seul, rien d'existant réécrit.
--
-- Le motif reste hors du journal (texte libre, qui peut citer l'usager) : l'entrée DEPLACER_UNE_OCCURRENCE nomme les
-- conflits, cette table garde le pourquoi. Chaque table porte l'établissement et l'usager de l'occurrence : l'export
-- complet l'emporte, la destruction de fin de contrat et la destruction ciblée d'un usager l'effacent.
create table deplacement_occurrence (
    identifiant        uuid          primary key,
    occurrence_id      uuid          not null references occurrence_intervention (identifiant),
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid,
    debut_quitte       timestamp     not null,
    fin_quittee        timestamp     not null,
    nouveau_debut      timestamp     not null,
    nouvelle_fin       timestamp     not null,
    deplace_par        varchar(128)  not null,
    deplace_a          timestamp     not null,
    motif_acceptation  varchar(512)
);
create index ix_deplacement_occurrence_occurrence on deplacement_occurrence (etablissement, occurrence_id);

create table conflit_accepte_au_deplacement (
    identifiant     uuid           primary key,
    deplacement_id  uuid           not null references deplacement_occurrence (identifiant),
    etablissement   varchar(32)    not null references etablissement (code),
    usager_id       uuid,
    rang            integer        not null,
    intervenant     varchar(128)   not null,
    nature          varchar(32)    not null,
    gravite         varchar(16)    not null,
    periodes        varchar(2000),
    competences     varchar(2000),
    consignes       text,
    ecarts          varchar(2000),
    constraint uq_conflit_accepte_au_deplacement_rang unique (deplacement_id, rang),
    constraint ck_conflit_accepte_au_deplacement_nature check (nature in (
        'CHEVAUCHEMENT', 'INDISPONIBILITE', 'COMPETENCE_MANQUANTE', 'PERMISSION_MANQUANTE', 'DEUX_INTERVENANTS_REQUIS',
        'COMPETENCE_ECHUE', 'REGLE_DE_TRAVAIL')),
    constraint ck_conflit_accepte_au_deplacement_gravite check (gravite in ('AVERTISSEMENT', 'BLOCAGE'))
);

comment on table deplacement_occurrence is 'Déplacement d''une occurrence (critères 5.3, 5.5 et 5.8, ADR-0184) : période quittée et nouvelle, auteur, instant, et motif des conflits acceptés ou levés; en ajout seul.';
comment on column deplacement_occurrence.identifiant is 'Identifiant du déplacement.';
comment on column deplacement_occurrence.occurrence_id is 'Occurrence déplacée (occurrence_intervention.identifiant).';
comment on column deplacement_occurrence.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column deplacement_occurrence.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column deplacement_occurrence.debut_quitte is 'Début de la période quittée (UTC).';
comment on column deplacement_occurrence.fin_quittee is 'Fin de la période quittée (UTC).';
comment on column deplacement_occurrence.nouveau_debut is 'Début de la nouvelle période (UTC).';
comment on column deplacement_occurrence.nouvelle_fin is 'Fin de la nouvelle période (UTC).';
comment on column deplacement_occurrence.deplace_par is 'Compte qui a déplacé l''occurrence.';
comment on column deplacement_occurrence.deplace_a is 'Instant du déplacement (UTC).';
comment on column deplacement_occurrence.motif_acceptation is 'Motif des conflits acceptés ou levés par dérogation (512 caractères au plus); NULL si le déplacement n''en a accepté aucun. Jamais écrit au journal.';

comment on table conflit_accepte_au_deplacement is 'Conflit relevé pour un participant au déplacement d''une occurrence et accepté avec le motif du déplacement : avertissement, ou conflit bloquant levé par dérogation (ADR-0184); en ajout seul.';
comment on column conflit_accepte_au_deplacement.identifiant is 'Identifiant de la ligne.';
comment on column conflit_accepte_au_deplacement.deplacement_id is 'Déplacement qui l''a accepté (deplacement_occurrence.identifiant).';
comment on column conflit_accepte_au_deplacement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column conflit_accepte_au_deplacement.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column conflit_accepte_au_deplacement.rang is 'Rang du conflit pour ce déplacement, à partir de 1, dans l''ordre du contrôle.';
comment on column conflit_accepte_au_deplacement.intervenant is 'Participant pour qui le conflit a été relevé (compte_utilisateur.identifiant).';
comment on column conflit_accepte_au_deplacement.nature is 'Nature du conflit : CHEVAUCHEMENT, INDISPONIBILITE, COMPETENCE_MANQUANTE, PERMISSION_MANQUANTE, DEUX_INTERVENANTS_REQUIS, COMPETENCE_ECHUE ou REGLE_DE_TRAVAIL.';
comment on column conflit_accepte_au_deplacement.gravite is 'Gravité selon la règle de l''établissement au moment du déplacement : AVERTISSEMENT (accepté avec un motif) ou BLOCAGE (levé par dérogation, permission planification.conflits.deroger).';
comment on column conflit_accepte_au_deplacement.periodes is 'Périodes en cause, intervalles ISO 8601 en UTC séparés par des points-virgules; NULL si aucune.';
comment on column conflit_accepte_au_deplacement.competences is 'Compétences manquantes ou échues (valeur_referentiel.id) séparées par des points-virgules; NULL si aucune.';
comment on column conflit_accepte_au_deplacement.consignes is 'Consignes de sécurité qui exigeaient deux intervenants (DEUX_INTERVENANTS_REQUIS), une par ligne; NULL pour les autres natures.';
comment on column conflit_accepte_au_deplacement.ecarts is 'Écarts aux règles de travail (REGLE_DE_TRAVAIL), au format de avertissement_accepte.ecarts; NULL pour les autres natures.';

--changeset telesoin:241-deplacements-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 5.3 et 5.5 : déplacements et conflits qu'ils acceptent en ajout seul, imposé par la base (seules les destructions consignées, FONC-S06, effacent), et cloisonnés par établissement (critère 13.9, ADR-0090).
create function deplacement_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Un déplacement d''occurrence et les conflits qu''il accepte sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger deplacement_occurrence_ajout_seul before update or delete on deplacement_occurrence
    for each row execute function deplacement_en_ajout_seul();
create trigger deplacement_occurrence_sans_troncature before truncate on deplacement_occurrence
    for each statement execute function deplacement_en_ajout_seul();
create trigger conflit_accepte_au_deplacement_ajout_seul before update or delete on conflit_accepte_au_deplacement
    for each row execute function deplacement_en_ajout_seul();
create trigger conflit_accepte_au_deplacement_sans_troncature before truncate on conflit_accepte_au_deplacement
    for each statement execute function deplacement_en_ajout_seul();

select telesoin_cloisonner('deplacement_occurrence');
select telesoin_cloisonner('conflit_accepte_au_deplacement');

comment on function deplacement_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des déplacements d''occurrence et des conflits qu''ils acceptent (critères 5.3 et 5.5, ADR-0184), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
