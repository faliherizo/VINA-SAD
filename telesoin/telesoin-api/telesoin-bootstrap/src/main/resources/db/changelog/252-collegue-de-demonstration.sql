--liquibase formatted sql

--changeset vina:252-collegue-de-demonstration contextFilter:demo
--comment: Marie Côté, infirmière de l'équipe de démonstration, reçoit un compte : une tâche se confie à une collègue.
-- ---------------------------------------------------------------------------
-- « inf.cote » est membre de l'équipe de démonstration depuis la 014, mais sans compte : la recherche des porteurs
-- (ADR-0203) ne propose que des comptes qui gèrent les tâches, et Julie Tremblay ne pouvait confier une tâche qu'à
-- elle-même. Même mot de passe que les autres comptes de démonstration (022), avec son propre sel. Contexte « demo »
-- seulement : jamais en production.
-- ---------------------------------------------------------------------------
insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'inf.cote', 'inf.cote', 'SQ-CN', 'Marie Côté, infirmière',
       '$2a$12$nH7M6/JRBUqMZGwKgJo71ebKMq9bODRkCTnY05XflNwxoq/K1pjfO', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'inf.cote');

insert into compte_role (compte, role)
select 'inf.cote', 'ROLE_TS_INTERVENANT'
where not exists (select 1 from compte_role where compte = 'inf.cote' and role = 'ROLE_TS_INTERVENANT');
