--liquibase formatted sql

--changeset vina:246-compte-partenaire-de-demonstration contextFilter:demo
--comment Compte de démonstration du portail partenaire (critères 8.2, 8.4 à 8.6, ADR-0047) : un compte, sans partenaire.
-- ---------------------------------------------------------------------------
-- Aucun compte de démonstration ne portait le rôle du portail partenaire : le portail ne se démontrait pas. Ce jeu
-- ajoute, au seul contexte « demo », le compte « partenaire.demonstration » (mot de passe « Telesoin2026! », comme
-- les autres comptes de démonstration, voir 022), avec son propre sel.
--
-- Il ne sème aucun partenaire : le type d'un partenaire est une valeur de référentiel semée à la première lecture,
-- qu'un jeu de données ne doit pas devancer (voir 203). Le partenaire s'inscrit au répertoire à l'écran, et
-- l'administration y rattache ce compte, comme elle le ferait pour un vrai prestataire.
-- ---------------------------------------------------------------------------

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'partenaire.demonstration', 'partenaire.demonstration', 'SQ-CN', 'Prestataire partenaire',
       '$2a$12$sg2dCuLslniC9j4ggloRLOx2XCcTwYobLWpt64ENySy0mWhDpfRS2', true, 0, null, null, false,
       current_timestamp
where not exists (select 1 from compte_utilisateur where identifiant = 'partenaire.demonstration');

insert into compte_role (compte, role)
select 'partenaire.demonstration', 'ROLE_TS_PARTENAIRE'
where not exists (select 1 from compte_role
                  where compte = 'partenaire.demonstration' and role = 'ROLE_TS_PARTENAIRE');
