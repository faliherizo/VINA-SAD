--liquibase formatted sql

--changeset vina:013-parcours-adaptatif
--comment: Questions conditionnelles et règles de suite — section 10.3 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — adapter le parcours selon les réponses
--
-- Deux mécanismes distincts, souvent confondus :
--
--   * `condition_question` / `condition_valeurs` — adaptent **ce qu'on
--     demande**. Une question n'est posée que si une réponse antérieure
--     l'appelle. Un questionnaire qui pose les mêmes vingt questions à tout le
--     monde n'est pas rempli, et les questions sans objet auxquelles on répond
--     quand même produisent des données fausses ;
--
--   * `questionnaire_regle_reponse` — adapte **ce qui s'ensuit**. Une réponse
--     déclenchante ouvre une tâche pour l'équipe. Sans cela, une réponse
--     alarmante attendait qu'un intervenant ouvre le dossier et la lise : le
--     questionnaire n'était qu'un formulaire d'archive.
--
-- Les deux sont rattachés à la **version** du questionnaire, non au
-- questionnaire : ils référencent des codes d'option que seule cette version
-- définit. Une reformulation qui changerait les codes doit emporter avec elle
-- les conditions et les règles qui s'y réfèrent.
--
-- Les valeurs attendues tiennent dans une colonne, séparées par des virgules :
-- ce sont des codes courts, en majuscules, sans virgule ni espace. Une table de
-- plus pour au plus quelques codes coûterait une jointure à chaque lecture de
-- questionnaire, c'est-à-dire à chaque ouverture de l'espace de l'usager.
-- ---------------------------------------------------------------------------

alter table questionnaire_question add column condition_question varchar(64);
alter table questionnaire_question add column condition_valeurs varchar(512);

alter table questionnaire_brouillon_question add column condition_question varchar(64);
alter table questionnaire_brouillon_question add column condition_valeurs varchar(512);

create table questionnaire_regle_reponse (
    questionnaire_version_id uuid        not null,
    rang                     integer     not null,
    code                     varchar(64) not null,
    code_question            varchar(64) not null,
    valeurs                  varchar(512) not null,
    consigne                 varchar(200) not null,
    delai_minutes            bigint      not null,
    constraint pk_questionnaire_regle_reponse primary key (questionnaire_version_id, rang),
    constraint fk_regle_reponse_version foreign key (questionnaire_version_id)
        references questionnaire_version (id) on delete cascade
);

-- Une règle se retrouve par son code au sein de sa version : c'est ce couple que
-- la tâche produite recopie, et deux règles homonymes rendraient la tâche
-- inattribuable à la règle qui l'a créée.
create unique index ux_regle_reponse_code
    on questionnaire_regle_reponse (questionnaire_version_id, code);

create index ix_regle_reponse_question
    on questionnaire_regle_reponse (questionnaire_version_id, code_question);
