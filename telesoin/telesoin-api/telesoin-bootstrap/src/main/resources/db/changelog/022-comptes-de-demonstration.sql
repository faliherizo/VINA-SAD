--liquibase formatted sql

--changeset vina:022-locataires-de-demonstration contextFilter:demo
--comment: Les deux établissements du pilote, inscrits à l'inventaire des locataires.
insert into locataire (identifiant, nom, region, raccorde_a, actif)
select 'SQ-CN', 'Santé Québec Capitale-Nationale — Universitaire', 'Capitale-Nationale',
       current_timestamp - interval '90' day, true
where not exists (select 1 from locataire where identifiant = 'SQ-CN');

insert into locataire (identifiant, nom, region, raccorde_a, actif)
select 'SQ-AT', 'Santé Québec Abitibi-Témiscamingue', 'Abitibi-Témiscamingue',
       current_timestamp - interval '90' day, true
where not exists (select 1 from locataire where identifiant = 'SQ-AT');

--changeset vina:022-comptes-de-demonstration contextFilter:demo
--comment: Un compte par profil, y compris celui de l'usager suivi.
-- ---------------------------------------------------------------------------
-- Le mot de passe est le même pour tous et figure en clair dans ce commentaire :
-- « Telesoin2026! ». Ce n'est pas un oubli. Ces comptes n'existent que sous le
-- contexte « demo », qui n'est jamais actif en production, et un jeu de
-- démonstration dont personne ne connaît les mots de passe ne se démontre pas.
-- Chaque empreinte porte néanmoins son propre sel : même mot de passe, empreintes
-- différentes, comme il se doit.
--
-- Tous portent « mot_de_passe_a_changer » à faux : un jeu de démonstration qui
-- exigerait un changement de mot de passe à chaque profil rendrait la
-- démonstration impraticable. Un compte créé par l'écran d'administration, lui,
-- le porte à vrai.
--
-- Le compte de l'usager mérite un mot : son identifiant de connexion est
-- « louise.tremblay », son identité métier l'UUID de sa fiche. C'est ce qui lui
-- permet de se connecter sans taper trente-six caractères, et au domaine de le
-- reconnaître comme le titulaire du dossier.
-- ---------------------------------------------------------------------------

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'admin.capitale', 'admin.capitale', 'SQ-CN', 'Administratrice des accès',
       '$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'admin.capitale');

insert into compte_role (compte, role)
select 'admin.capitale', 'ROLE_TS_ADMINISTRATION'
where not exists (select 1 from compte_role where compte = 'admin.capitale' and role = 'ROLE_TS_ADMINISTRATION');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'inf.tremblay', 'inf.tremblay', 'SQ-CN', 'Julie Tremblay, infirmière',
       '$2a$12$r4QptOZgU4Rm1GevJIt0zucPxIyAARK5oQwMNIoO.8wGZEoCsD686', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'inf.tremblay');

insert into compte_role (compte, role)
select 'inf.tremblay', 'ROLE_TS_INTERVENANT'
where not exists (select 1 from compte_role where compte = 'inf.tremblay' and role = 'ROLE_TS_INTERVENANT');

insert into compte_role (compte, role)
select 'inf.tremblay', 'ROLE_TS_INSCRIPTION'
where not exists (select 1 from compte_role where compte = 'inf.tremblay' and role = 'ROLE_TS_INSCRIPTION');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'agent.inscription', 'agent.inscription', 'SQ-CN', 'Agent d’inscription',
       '$2a$12$WsTuzXVyWAtKkQ0Xx364m.2OBOFizwSjshP.5z9FiC4pPjC/lBvKK', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'agent.inscription');

insert into compte_role (compte, role)
select 'agent.inscription', 'ROLE_TS_INSCRIPTION'
where not exists (select 1 from compte_role where compte = 'agent.inscription' and role = 'ROLE_TS_INSCRIPTION');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'dr.gagnon', 'dr.gagnon', 'SQ-CN', 'Docteur Gagnon, pilote clinique',
       '$2a$12$KTTQ8F8qMs8wpEDlZCaalOkcuB4KP5.dt2bUVK5lNj4gCyT617fIO', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'dr.gagnon');

insert into compte_role (compte, role)
select 'dr.gagnon', 'ROLE_TS_PILOTAGE'
where not exists (select 1 from compte_role where compte = 'dr.gagnon' and role = 'ROLE_TS_PILOTAGE');

insert into compte_role (compte, role)
select 'dr.gagnon', 'ROLE_TS_EXTRACTION'
where not exists (select 1 from compte_role where compte = 'dr.gagnon' and role = 'ROLE_TS_EXTRACTION');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'magasin.capitale', 'magasin.capitale', 'SQ-CN', 'Magasinier du parc',
       '$2a$12$y6PqFMFCEKY1E6lW8jiyg.13i57FtN4p8Fbm0fyalMwBQHaB83t7.', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'magasin.capitale');

insert into compte_role (compte, role)
select 'magasin.capitale', 'ROLE_TS_PARC'
where not exists (select 1 from compte_role where compte = 'magasin.capitale' and role = 'ROLE_TS_PARC');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'louise.tremblay', '11111111-1111-4111-8111-111111111111', 'SQ-CN', 'Louise Tremblay',
       '$2a$12$DyRQwUP2Gty6IIjzqh5kWuJJLhC56BuoOjP63KehyS9gKrkRbfhXW', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'louise.tremblay');

insert into compte_role (compte, role)
select 'louise.tremblay', 'ROLE_TS_USAGER'
where not exists (select 1 from compte_role where compte = 'louise.tremblay' and role = 'ROLE_TS_USAGER');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'proche.demonstration', 'proche.demonstration', 'SQ-CN', 'Proche aidant de Louise Tremblay',
       '$2a$12$56c1LI37YDETMQW72xnArO3XwPHCS305S8mRiMZnRBPhPPOXS8pjy', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'proche.demonstration');

insert into compte_role (compte, role)
select 'proche.demonstration', 'ROLE_TS_PROCHE'
where not exists (select 1 from compte_role where compte = 'proche.demonstration' and role = 'ROLE_TS_PROCHE');

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'rpa.demonstration', 'rpa.demonstration', 'SQ-CN', 'Personnel de résidence',
       '$2a$12$u80UCx2cH8uC3V46RI4HSuYpfJ6PYHv3IrmIAooaRkLO1aMc.F3hW', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'rpa.demonstration');

insert into compte_role (compte, role)
select 'rpa.demonstration', 'ROLE_TS_MILIEU_VIE'
where not exists (select 1 from compte_role where compte = 'rpa.demonstration' and role = 'ROLE_TS_MILIEU_VIE');
