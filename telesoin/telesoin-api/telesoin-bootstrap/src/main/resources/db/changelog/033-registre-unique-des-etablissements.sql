--liquibase formatted sql

--changeset telesoin:033-registre-unique-des-etablissements
--comment US-101 / ADR-0002 : fusion des registres « locataire » et « etablissement ».
--
-- Deux tables décrivaient la même notion. Le super-administrateur inscrivait et suspendait dans
-- « etablissement »; l'ouverture de session ne lisait que « locataire ». Conséquences : suspendre
-- un établissement n'empêchait pas ses comptes de se connecter, et les comptes d'un établissement
-- nouvellement inscrit ne pouvaient pas se connecter du tout. Il n'en reste qu'une.
--
-- Fusion sans perte et prudente :
--   * tout locataire absent du registre y est inscrit, avec son nom et sa date de raccordement;
--   * un établissement suspendu dans l'une OU l'autre table reste suspendu — en cas de doute, on ne
--     rouvre pas un accès que quelqu'un a fermé;
--   * la région, texte libre, est conservée dans une colonne du registre; elle deviendra une
--     valeur du référentiel des régions d'hébergement (US-101, incrément 2);
--   * le changelog 028 avait inscrit chaque établissement avec son CODE pour nom, faute de mieux :
--     le vrai nom, connu du locataire, le remplace. Un nom saisi depuis au registre est conservé.
--   * le nom du registre est élargi à la longueur de celui du locataire, pour ne rien tronquer.

alter table etablissement add column region varchar(120);
alter table etablissement alter column nom type varchar(180);

insert into etablissement (code, nom, actif, inscrit_a, inscrit_par)
select l.identifiant, l.nom, l.actif, l.raccorde_a, 'migration-033'
from locataire l
where not exists (select 1 from etablissement e where e.code = l.identifiant);

update etablissement e
   set actif = false
 where exists (select 1 from locataire l where l.identifiant = e.code and l.actif = false);

update etablissement e
   set nom = (select l.nom from locataire l where l.identifiant = e.code)
 where e.nom = e.code
   and exists (select 1 from locataire l where l.identifiant = e.code);

update etablissement e
   set region = (select l.region from locataire l where l.identifiant = e.code)
 where e.region is null
   and exists (select 1 from locataire l where l.identifiant = e.code);

drop table locataire;

--rollback create table locataire (identifiant varchar(32) primary key, nom varchar(180) not null, region varchar(120), raccorde_a timestamp not null, actif boolean not null default true);
--rollback insert into locataire (identifiant, nom, region, raccorde_a, actif) select code, nom, region, inscrit_a, actif from etablissement;
--rollback alter table etablissement drop column region;
--rollback alter table etablissement alter column nom type varchar(160);
