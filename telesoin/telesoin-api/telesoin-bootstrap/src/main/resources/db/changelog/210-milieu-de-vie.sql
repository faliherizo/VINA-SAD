--liquibase formatted sql

--changeset telesoin:210-milieu-de-vie
--comment Addenda 1, Q15 (critères 3.2, 5.2 et 8.3 du Devis, ADR-0172) : milieu de vie de l'usager au dossier, déclaré depuis un jour, en ajout seul; la planification en tire le lieu d'intervention par défaut.
--
-- Une ligne par déclaration : un déménagement, une admission en ressource ou une correction du même jour s'ajoutent,
-- rien ne se réécrit. La période se lit : chaque milieu vaut depuis son jour jusqu'à la veille du suivant.
-- La table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la
-- destruction ciblée d'un usager l'effacent sans classement particulier.
create table milieu_de_vie (
    identifiant       uuid          primary key,
    etablissement     varchar(32)   not null references etablissement (code),
    usager_id         uuid          not null,
    type_valeur_id    uuid          not null references valeur_referentiel (id),
    ressource_id      uuid,
    precision_milieu  varchar(200),
    adresse           varchar(300)  not null,
    depuis            date          not null,
    declare_par       varchar(128)  not null,
    declare_le        timestamp     not null
);
create index ix_milieu_de_vie_usager on milieu_de_vie (etablissement, usager_id);

comment on table milieu_de_vie is 'Milieu de vie déclaré d''un usager, depuis un jour (addenda 1, Q15; ADR-0172) : domicile, RPA, RI, RTF, CHSLD…; en ajout seul. La planification y lit le lieu d''intervention par défaut.';
comment on column milieu_de_vie.identifiant is 'Identifiant de la déclaration.';
comment on column milieu_de_vie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column milieu_de_vie.usager_id is 'Usager (usager.identifiant).';
comment on column milieu_de_vie.type_valeur_id is 'Type de milieu (valeur_referentiel.id, type milieu-de-vie).';
comment on column milieu_de_vie.ressource_id is 'Ressource qui héberge l''usager (partenaire.identifiant), si elle est au répertoire; sans clé étrangère, le module des partenaires étant facultatif. NULL sinon.';
comment on column milieu_de_vie.precision_milieu is 'Précision en clair : nom d''une résidence hors répertoire, chambre…; NULL si aucune.';
comment on column milieu_de_vie.adresse is 'Adresse où l''on intervient, figée à la déclaration.';
comment on column milieu_de_vie.depuis is 'Premier jour où l''usager vit dans ce milieu; il vaut jusqu''à la veille de la déclaration suivante.';
comment on column milieu_de_vie.declare_par is 'Compte qui a déclaré.';
comment on column milieu_de_vie.declare_le is 'Instant de la déclaration (UTC); entre deux déclarations du même jour, la plus récente corrige l''autre.';

--changeset telesoin:210-milieu-de-vie-postgres dbms:postgresql
--comment Addenda 1, Q15 : milieu de vie en ajout seul, comme l'historique de la fiche (073); seules les destructions sur instruction (FONC-S06, FONC-S07) l'effacent. Cloisonné par établissement (ADR-0090).
create trigger milieu_de_vie_ajout_seul before update or delete on milieu_de_vie
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger milieu_de_vie_sans_troncature before truncate on milieu_de_vie
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
select telesoin_cloisonner('milieu_de_vie');
