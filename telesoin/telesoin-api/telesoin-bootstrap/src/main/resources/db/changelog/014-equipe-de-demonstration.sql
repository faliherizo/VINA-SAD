--liquibase formatted sql

--changeset vina:014-equipe-demonstration contextFilter:demo
--comment: Une équipe responsable pour les épisodes de démonstration.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — équipe de démonstration
--
-- Les épisodes de démonstration n'avaient aucune équipe responsable. Le modèle
-- l'autorise — un épisode peut être suivi sans équipe constituée — mais deux
-- fonctions en dépendent, et paraissaient donc vides sur la démonstration :
--
--   * la liste des personnes joignables avant un appel, qui montre l'équipe de
--     soins de l'épisode. Sans équipe, l'usager ne voyait personne à appeler ;
--   * les tâches dérivées d'une réponse à un questionnaire, qui reviennent à
--     l'équipe responsable.
--
-- Ce jeu de données ne s'applique qu'au contexte « demo » : une installation
-- réelle constitue ses équipes depuis l'écran d'organisation.
-- ---------------------------------------------------------------------------

insert into territoire (code, etablissement, libelle)
values ('NORD', 'SQ-CN', 'Territoire Nord')
on conflict do nothing;

insert into point_de_service (code, etablissement, code_territoire, libelle)
values ('CLSC-NORD', 'SQ-CN', 'NORD', 'CLSC du secteur Nord')
on conflict do nothing;

insert into equipe (identifiant, etablissement, code_point_de_service, libelle, active)
values ('ea000000-0000-4000-8000-000000000001', 'SQ-CN', 'CLSC-NORD',
        'Soutien à domicile — secteur Nord', true)
on conflict do nothing;

insert into equipe_membre (equipe_id, identifiant_utilisateur)
values ('ea000000-0000-4000-8000-000000000001', 'inf.tremblay'),
       ('ea000000-0000-4000-8000-000000000001', 'inf.cote')
on conflict do nothing;

-- Les épisodes de l'établissement Capitale-Nationale reçoivent cette équipe.
-- Ceux des autres établissements n'y touchent pas : une équipe ne franchit
-- jamais la frontière d'un établissement.
update episode_suivi
   set equipe_id = 'ea000000-0000-4000-8000-000000000001'
 where etablissement = 'SQ-CN'
   and equipe_id is null;
