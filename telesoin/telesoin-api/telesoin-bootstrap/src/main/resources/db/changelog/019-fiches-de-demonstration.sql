--liquibase formatted sql

--changeset vina:019-fiches-educatives contextFilter:demo
--comment: Deux fiches d'enseignement publiées, et une remise à l'usagère du jeu de démonstration.
-- ---------------------------------------------------------------------------
-- Le contenu éducatif existait comme fonction, sans aucun contenu : l'écran des
-- fiches — sur le web comme sur le téléphone — annonçait donc à chaque
-- démonstration que l'équipe n'avait rien remis. Une fonction qu'on ne peut
-- montrer se lit comme une fonction absente.
--
-- Les deux fiches portent volontairement sur le geste, non sur la maladie :
-- c'est ce qu'un enseignement à distance sait faire, et cela évite de laisser
-- croire que la plateforme distribue de l'information diagnostique.
--
-- Une seule est remise, et non lue. C'est ce qui rend l'accusé de lecture
-- observable : avec deux fiches déjà lues, le bouton n'apparaîtrait jamais.
-- ---------------------------------------------------------------------------
insert into fiche_educative (code, numero_version, etablissement, titre, resume, contenu, langue,
                             publiee_a, publiee_par)
values
  ('OXYMETRE-BON-USAGE', 1, 'SQ-CN', 'Bien mesurer sa saturation',
   'Comment placer l''oxymètre et quand faire la mesure.',
   'Posez l''oxymètre sur l''index ou le majeur, main réchauffée et au repos.' || chr(10) ||
   chr(10) ||
   'Restez assis, sans parler, pendant une minute avant de lire la valeur.' || chr(10) ||
   chr(10) ||
   'Retirez le vernis à ongles du doigt utilisé : il fausse la lecture.' || chr(10) ||
   chr(10) ||
   'Notez la mesure même si elle vous surprend. C''est votre équipe qui l''interprète ; ' ||
   'une valeur écartée est une valeur qu''elle ne verra jamais.',
   'fr-CA', current_timestamp - interval '30' day, 'pilote.demonstration'),
  ('PESEE-QUOTIDIENNE', 1, 'SQ-CN', 'Se peser chaque jour, au même moment',
   'Pourquoi l''heure de la pesée compte autant que le chiffre.',
   'Pesez-vous le matin, après être allé à la toilette et avant de déjeuner.' || chr(10) ||
   chr(10) ||
   'Toujours la même balance, posée sur un sol dur — un tapis modifie la mesure.' || chr(10) ||
   chr(10) ||
   'En vêtements légers, ou toujours les mêmes.' || chr(10) ||
   chr(10) ||
   'Ce que votre équipe surveille n''est pas votre poids, mais sa variation d''un jour à l''autre. ' ||
   'Une pesée faite le soir un jour et le matin le lendemain fabrique une variation qui n''existe pas.',
   'fr-CA', current_timestamp - interval '30' day, 'pilote.demonstration');

insert into remise_fiche (identifiant, usager_id, etablissement, code_fiche, numero_version,
                          remise_par, remise_a, lue_a)
values
  ('c0000000-0000-4000-8000-000000000001', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'OXYMETRE-BON-USAGE', 1, 'inf.tremblay', current_timestamp - interval '3' day, null),
  ('c0000000-0000-4000-8000-000000000002', '11111111-1111-4111-8111-111111111111', 'SQ-CN',
   'PESEE-QUOTIDIENNE', 1, 'inf.tremblay', current_timestamp - interval '9' day,
   current_timestamp - interval '8' day);
