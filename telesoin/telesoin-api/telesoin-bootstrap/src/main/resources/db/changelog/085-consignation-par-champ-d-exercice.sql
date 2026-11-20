--liquibase formatted sql

--changeset telesoin:085-consignation-par-champ-d-exercice
--comment Lot D2 (critères 4.1, 4.6 et 4.7 du Devis, ADR-0039) : règles de consignation par type de note et par formulaire, champs d'exercice attribués aux comptes, addenda des notes, corrections des fiches de formulaire.
--
-- Les champs d'exercice sont des valeurs du référentiel « profession » (valeur_referentiel) : aucune
-- catégorie d'intervenants n'est codée. La règle d'un type d'information se redéfinit par une ligne
-- nouvelle, la plus récente faisant foi; le registre des champs d'un compte inscrit attributions et
-- retraits, comme celui des rôles (057). L'addenda complète une note sans la rectifier; la correction
-- d'une fiche lie une fiche nouvelle (reponse_questionnaire) à celle qu'elle corrige, qui reste lisible.
--
-- Chaque table porte l'établissement : l'export complet l'emporte et la destruction de fin de contrat
-- l'efface sans classement particulier. L'addenda et la correction de fiche portent aussi l'usager : la
-- destruction ciblée d'un usager les efface avec ses notes et ses fiches. Rien d'existant n'est réécrit,
-- et aucune règle n'est semée : sans règle, la consignation reste ouverte à la permission, le motif de
-- correction exigé (ADR-0023).

create table regle_de_consignation (
    identifiant              uuid         primary key,
    etablissement            varchar(32)  not null references etablissement (code),
    nature                   varchar(32)  not null,
    reference                varchar(64)  not null,
    motif_correction_exige   boolean      not null,
    definie_par              varchar(128) not null,
    definie_a                timestamp    not null,
    constraint ck_regle_de_consignation_nature check (nature in ('TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE')),
    constraint uq_regle_de_consignation_definition unique (etablissement, nature, reference, definie_a)
);
-- La règle en vigueur : la définition la plus récente d'un type d'information.
create index ix_regle_de_consignation_reference on regle_de_consignation (etablissement, nature, reference, definie_a);

create table regle_de_consignation_champ (
    regle_id        uuid        not null references regle_de_consignation (identifiant),
    etablissement   varchar(32) not null,
    champ_valeur_id uuid        not null references valeur_referentiel (id),
    constraint pk_regle_de_consignation_champ primary key (regle_id, champ_valeur_id)
);

create table champ_d_exercice_mouvement (
    identifiant     uuid         primary key,
    etablissement   varchar(32)  not null references etablissement (code),
    compte          varchar(128) not null,
    champ_valeur_id uuid         not null references valeur_referentiel (id),
    attribution     boolean      not null,
    inscrit_par     varchar(128) not null,
    inscrit_a       timestamp    not null,
    rang            bigint       not null,
    constraint uq_champ_d_exercice_mouvement_rang unique (etablissement, compte, rang)
);

create table note_intervention_addenda (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null,
    usager_id     uuid          not null,
    note_id       uuid          not null references note_intervention (identifiant),
    texte         varchar(4000) not null,
    auteur        varchar(128)  not null,
    consigne_a    timestamp     not null
);
create index ix_note_intervention_addenda_note on note_intervention_addenda (etablissement, note_id);

create table fiche_correction (
    identifiant      uuid         primary key,
    etablissement    varchar(32)  not null,
    usager_id        uuid         not null,
    fiche_corrigee   uuid         not null references reponse_questionnaire (id),
    fiche_corrective uuid         not null references reponse_questionnaire (id),
    motif            varchar(512),
    auteur           varchar(128) not null,
    consignee_a      timestamp    not null,
    constraint uq_fiche_correction_corrective unique (fiche_corrective),
    constraint ck_fiche_correction_distinctes check (fiche_corrigee <> fiche_corrective)
);
create index ix_fiche_correction_usager on fiche_correction (etablissement, usager_id);

comment on table regle_de_consignation is 'Règle de consignation d''un type de note ou d''un formulaire clinique (critères 4.1 et 4.7 du Devis, ADR-0039); en ajout seul, la définition la plus récente fait foi.';
comment on column regle_de_consignation.identifiant is 'Identifiant de la définition.';
comment on column regle_de_consignation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regle_de_consignation.nature is 'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention) ou FICHE_DE_FORMULAIRE (référence : code du formulaire).';
comment on column regle_de_consignation.reference is 'Type d''information visé : identifiant de la valeur du type de note, ou code du formulaire.';
comment on column regle_de_consignation.motif_correction_exige is 'Vrai si toute correction de ce type d''information exige un motif (critère 4.7).';
comment on column regle_de_consignation.definie_par is 'Compte qui a défini la règle.';
comment on column regle_de_consignation.definie_a is 'Instant de la définition (UTC).';

comment on table regle_de_consignation_champ is 'Champs d''exercice qui ouvrent la consignation d''une définition de règle (critère 4.1); aucun : la permission seule décide.';
comment on column regle_de_consignation_champ.regle_id is 'Définition de la règle (regle_de_consignation.identifiant).';
comment on column regle_de_consignation_champ.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column regle_de_consignation_champ.champ_valeur_id is 'Champ d''exercice autorisé (valeur_referentiel.id, type profession).';

comment on table champ_d_exercice_mouvement is 'Registre des champs d''exercice attribués aux comptes et retirés par l''administration (critère 4.1); en ajout seul.';
comment on column champ_d_exercice_mouvement.identifiant is 'Identifiant du mouvement.';
comment on column champ_d_exercice_mouvement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column champ_d_exercice_mouvement.compte is 'Compte visé (compte_utilisateur.identifiant).';
comment on column champ_d_exercice_mouvement.champ_valeur_id is 'Champ d''exercice (valeur_referentiel.id, type profession).';
comment on column champ_d_exercice_mouvement.attribution is 'Vrai pour une attribution, faux pour un retrait.';
comment on column champ_d_exercice_mouvement.inscrit_par is 'Compte de l''administration qui a inscrit le mouvement.';
comment on column champ_d_exercice_mouvement.inscrit_a is 'Instant de l''inscription (UTC).';
comment on column champ_d_exercice_mouvement.rang is 'Ordre d''inscription des mouvements d''un compte, à partir de 1.';

comment on table note_intervention_addenda is 'Addenda d''une note d''intervention (critère 4.6 du Devis, ADR-0039) : complément qui ne la rectifie pas; en ajout seul.';
comment on column note_intervention_addenda.identifiant is 'Identifiant de l''addenda.';
comment on column note_intervention_addenda.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column note_intervention_addenda.usager_id is 'Usager de la note complétée (usager.identifiant).';
comment on column note_intervention_addenda.note_id is 'Note complétée (note_intervention.identifiant), qui reste inchangée.';
comment on column note_intervention_addenda.texte is 'Texte de l''addenda.';
comment on column note_intervention_addenda.auteur is 'Compte qui a ajouté l''addenda.';
comment on column note_intervention_addenda.consigne_a is 'Instant de la consignation de l''addenda (UTC).';

comment on table fiche_correction is 'Correction d''une fiche de formulaire par une fiche nouvelle (critères 4.6 et 4.7 du Devis, ADR-0039); l''originale reste lisible; en ajout seul.';
comment on column fiche_correction.identifiant is 'Identifiant de la correction.';
comment on column fiche_correction.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_correction.usager_id is 'Usager des deux fiches (usager.identifiant).';
comment on column fiche_correction.fiche_corrigee is 'Fiche corrigée (reponse_questionnaire.id), qui reste lisible et inchangée.';
comment on column fiche_correction.fiche_corrective is 'Fiche qui la corrige (reponse_questionnaire.id), du même formulaire et de la même version.';
comment on column fiche_correction.motif is 'Motif de la correction; NULL si la règle du formulaire le rendait facultatif et qu''aucun n''a été saisi.';
comment on column fiche_correction.auteur is 'Compte qui a corrigé la fiche.';
comment on column fiche_correction.consignee_a is 'Instant de la correction (UTC).';

--changeset telesoin:085-consignation-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 4.1, 4.6 et 4.7 : règles, registre des champs, addenda et corrections de fiches en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
--
-- Mêmes exceptions que les lots précédents, aux mêmes conditions vérifiées par la base. Les règles et le
-- registre des champs ne nomment aucun usager : seule la fin de contrat les efface. L'addenda et la
-- correction de fiche portent l'usager : sa destruction sur instruction les efface aussi. Sous H2 (profil de
-- développement), l'ajout seul n'est tenu que par les dépôts, qui n'offrent ni modification ni suppression.
create function consignation_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les règles de consignation et les champs d''exercice sont en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create function complements_cliniques_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'Un addenda ou une correction de fiche s''ajoute sans jamais se réécrire : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger regle_de_consignation_ajout_seul before update or delete on regle_de_consignation
    for each row execute function consignation_en_ajout_seul();
create trigger regle_de_consignation_sans_troncature before truncate on regle_de_consignation
    for each statement execute function consignation_en_ajout_seul();
create trigger regle_de_consignation_champ_ajout_seul before update or delete on regle_de_consignation_champ
    for each row execute function consignation_en_ajout_seul();
create trigger regle_de_consignation_champ_sans_troncature before truncate on regle_de_consignation_champ
    for each statement execute function consignation_en_ajout_seul();
create trigger champ_d_exercice_mouvement_ajout_seul before update or delete on champ_d_exercice_mouvement
    for each row execute function consignation_en_ajout_seul();
create trigger champ_d_exercice_mouvement_sans_troncature before truncate on champ_d_exercice_mouvement
    for each statement execute function consignation_en_ajout_seul();
create trigger note_intervention_addenda_ajout_seul before update or delete on note_intervention_addenda
    for each row execute function complements_cliniques_en_ajout_seul();
create trigger note_intervention_addenda_sans_troncature before truncate on note_intervention_addenda
    for each statement execute function complements_cliniques_en_ajout_seul();
create trigger fiche_correction_ajout_seul before update or delete on fiche_correction
    for each row execute function complements_cliniques_en_ajout_seul();
create trigger fiche_correction_sans_troncature before truncate on fiche_correction
    for each statement execute function complements_cliniques_en_ajout_seul();

comment on function consignation_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des règles de consignation et du registre des champs d''exercice (critères 4.1 et 4.7), sauf la suppression par une destruction de fin de contrat en cours (FONC-S07).';
comment on function complements_cliniques_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des addenda de notes et des corrections de fiches (critères 4.6 et 4.7), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
