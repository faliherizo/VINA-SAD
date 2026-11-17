--liquibase formatted sql

--changeset vina:027-resume-pour-l-usager
--comment: Résumé de lecture écrit dans les mots de la personne suivie.
-- ---------------------------------------------------------------------------
-- L'espace de l'usager affichait le résumé rédigé pour l'équipe : « hors seuil »,
-- « alerte du protocole », les valeurs et les bornes. C'est le vocabulaire juste
-- entre soignants, et exactement celui que cet espace est fait pour ne pas
-- montrer — il rend inquiétant ce que personne n'est là pour expliquer.
--
-- La colonne n'est pas facultative : une lecture qu'on ne sait pas expliquer à la
-- personne qu'elle concerne n'est pas finie. Les lectures déjà produites reçoivent
-- un texte neutre et vrai, plutôt qu'une reprise édulcorée du résumé
-- professionnel : personne ne les a écrites pour elle, et le prétendre serait pire
-- que de l'admettre.
-- ---------------------------------------------------------------------------

alter table synthese_clinique
    add column resume_usager varchar(400);

update synthese_clinique
set resume_usager = 'Vos données ont été relues par votre équipe de soins. '
                    || 'Le détail de cette lecture est conservé à votre dossier ; '
                    || 'votre équipe vous en parlera si quelque chose l''appelle.'
where resume_usager is null;

alter table synthese_clinique
    alter column resume_usager set not null;

--rollback alter table synthese_clinique drop column resume_usager;
