--liquibase formatted sql

--changeset vina:028-registre-des-etablissements
--comment: Registre des locataires, et rôle d'exploitant de la plateforme.
-- ---------------------------------------------------------------------------
-- Le code d'établissement existait comme discriminant — porté par chaque table —
-- sans exister nulle part comme objet. Cela suffisait tant que les locataires
-- étaient créés par migration ; plus dès qu'il faut en inscrire un sans toucher
-- au schéma, savoir lesquels existent, ou en suspendre un.
--
-- C'est la seule table du schéma qui ne porte PAS de colonne « etablissement » :
-- elle est le registre des cloisons, non une donnée cloisonnée.
--
-- On y inscrit les établissements déjà présents dans les données, déduits de ce
-- que porte la table des comptes : inventer un registre qui ignore les locataires
-- existants les rendrait invisibles à l'exploitant.
-- ---------------------------------------------------------------------------

create table etablissement (
    code        varchar(32)  not null primary key,
    nom         varchar(160) not null,
    actif       boolean      not null default true,
    inscrit_a   timestamp    not null,
    inscrit_par varchar(64)  not null
);

insert into etablissement (code, nom, actif, inscrit_a, inscrit_par)
select distinct c.etablissement,
       c.etablissement,
       true,
       now(),
       'migration-028'
from compte_utilisateur c
where not exists (select 1 from etablissement e where e.code = c.etablissement);

--rollback drop table etablissement;

--changeset vina:028-compte-exploitant contextFilter:demo
--comment: Compte d'exploitation de démonstration — inscrit les établissements au registre.
-- ---------------------------------------------------------------------------
-- Il porte le rôle d'exploitant, et lui seul : aucun rôle clinique, dans aucun
-- établissement. Son « etablissement » est celui où son compte est hébergé — il
-- ne lui donne aucun droit particulier sur ce locataire, puisque le rôle
-- n'accorde que le registre.
-- ---------------------------------------------------------------------------

insert into compte_utilisateur (identifiant, identifiant_metier, etablissement,
                                nom_affichage, empreinte_mot_de_passe, actif,
                                echecs_consecutifs, verrouille_jusqua, derniere_connexion,
                                mot_de_passe_a_changer, creee_a)
select 'exploitation', 'exploitation', 'SQ-CN', 'Exploitation de la plateforme',
       '$2a$12$xIpHavm8MbBQzrw48scLP.IjhY.TyuVldryWSijDYe4pTXHRd.oCi', true, 0, null, null, false,
       current_timestamp - interval '90' day
where not exists (select 1 from compte_utilisateur where identifiant = 'exploitation');

insert into compte_role (compte, role)
select 'exploitation', 'ROLE_TS_SUPER_ADMIN'
where not exists (select 1 from compte_role where compte = 'exploitation' and role = 'ROLE_TS_SUPER_ADMIN');

--rollback delete from compte_role where compte = 'exploitation';
--rollback delete from compte_utilisateur where identifiant = 'exploitation';
