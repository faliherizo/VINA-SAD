--liquibase formatted sql

--changeset vina:010-questions-enrichies
--comment: Texte d'aide par question et codes d'option distincts des libellés.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — enrichissement des questions
--
-- Deux ajouts, repris du filtre d'orientation du socle existant :
--
--   * `aide` — l'équivalent de la `description` de leur modèle de question. Il
--     permet à une question de rester courte tout en demeurant compréhensible ;
--   * `code` sur l'option de réponse — l'équivalent de leur couple clé/valeur.
--     C'est le code qui part à l'extraction, le libellé n'étant que ce que
--     l'usager a lu. Sans cette séparation, reformuler « Un peu plus » en
--     « Un peu plus qu'hier » coupe la série de données en deux, et quatorze
--     mois d'évaluation deviennent deux moitiés incomparables.
--
-- Les options déjà en base reçoivent un code dérivé de leur libellé : c'est
-- exact pour l'existant, et l'éditeur impose désormais un code explicite.
-- ---------------------------------------------------------------------------

alter table questionnaire_question add column aide varchar(1024);
alter table questionnaire_brouillon_question add column aide varchar(1024);

alter table questionnaire_question_choix add column code varchar(64);

update questionnaire_question_choix
   set code = upper(replace(replace(replace(replace(replace(replace(
                 libelle, '''', ''), ' ', '_'), 'é', 'E'), 'è', 'E'), 'à', 'A'), 'ç', 'C'))
 where code is null;
