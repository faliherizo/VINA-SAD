--liquibase formatted sql

--changeset telesoin:081-rapports-vues-et-dictionnaire
--comment Lot K1 (critères 11.2 et 11.4 du Devis, ADR-0034) : vues de rapport enregistrées et partagées, dictionnaire des interventions et des services et ses correspondances datées.
--
-- Une vue de rapport ne garde que des paramètres (rapport, période glissante, territoire, filtres, tri) :
-- aucun résultat n'est stocké, le rapport se recalcule à l'ouverture sous les droits de celui qui l'ouvre
-- (AD-26). Elle appartient au compte de son auteur (compte_utilisateur.identifiant); la destruction d'un
-- compte l'emporte, par le rattachement déclaré dans PerimetreDeLaDestruction, sans clé étrangère pour ne
-- pas lier l'ordre des destructions à une colonne de texte.
--
-- Le dictionnaire complète des valeurs de référentiel existantes (type-d-intervention, service-offert) sans
-- les recopier : code, libellés, ordre, activation et code externe restent dans valeur_referentiel. Les
-- unités de mesure et les nomenclatures externes sont deux référentiels déclarés par le code et semés au
-- chargement, comme les autres (ConfigurationReferentiels). Aucune définition, durée ni correspondance n'est
-- semée : ce sont des données de l'établissement.
--
-- Chaque table porte l'établissement : l'export complet l'emporte et la destruction de fin de contrat l'efface
-- sans classement particulier. Aucune ne nomme un usager.

create table vue_de_rapport (
    identifiant     uuid         primary key,
    etablissement   varchar(32)  not null references etablissement (code),
    proprietaire    varchar(128) not null,
    nom             varchar(120) not null,
    code_rapport    varchar(40)  not null,
    periode_jours   integer      not null,
    code_territoire varchar(64),
    tri_colonne     varchar(64),
    tri_sens        varchar(12),
    partage         varchar(16)  not null,
    equipe_id       uuid,
    creee_a         timestamp    not null,
    modifiee_a      timestamp    not null,
    constraint uq_vue_de_rapport_nom unique (etablissement, proprietaire, nom),
    constraint ck_vue_de_rapport_periode check (periode_jours between 1 and 460),
    constraint ck_vue_de_rapport_tri check ((tri_colonne is null and tri_sens is null)
                                            or (tri_colonne is not null and tri_sens in ('CROISSANT', 'DECROISSANT'))),
    constraint ck_vue_de_rapport_partage check ((partage in ('PERSONNELLE', 'ETABLISSEMENT') and equipe_id is null)
                                                or (partage = 'EQUIPE' and equipe_id is not null))
);
-- Les vues qu'une personne voit : les siennes, celles de l'établissement et celles de ses équipes.
create index ix_vue_de_rapport_proprietaire on vue_de_rapport (etablissement, proprietaire);
create index ix_vue_de_rapport_partage on vue_de_rapport (etablissement, partage, equipe_id);

create table vue_de_rapport_filtre (
    vue_id        uuid         not null references vue_de_rapport (identifiant),
    rang          integer      not null,
    etablissement varchar(32)  not null,
    colonne       varchar(64)  not null,
    operateur     varchar(12)  not null,
    valeur        varchar(200) not null,
    constraint pk_vue_de_rapport_filtre primary key (vue_id, rang),
    constraint ck_vue_de_rapport_filtre_operateur check (operateur in ('CONTIENT', 'EGAL', 'AU_MOINS', 'AU_PLUS'))
);

create table dictionnaire_entree (
    identifiant          uuid          primary key,
    etablissement        varchar(32)   not null references etablissement (code),
    type_referentiel     varchar(60)   not null,
    valeur_id            uuid          not null references valeur_referentiel (id),
    definition           varchar(2000) not null,
    unite_valeur_id      uuid          references valeur_referentiel (id),
    duree_normee_minutes integer,
    valide_du            date          not null,
    valide_au            date,
    modifiee_par         varchar(128)  not null,
    modifiee_a           timestamp     not null,
    constraint uq_dictionnaire_entree_valeur unique (etablissement, valeur_id),
    constraint ck_dictionnaire_entree_type check (type_referentiel in ('type-d-intervention', 'service-offert')),
    constraint ck_dictionnaire_entree_duree check (duree_normee_minutes is null
                                                   or duree_normee_minutes between 1 and 1440),
    constraint ck_dictionnaire_entree_validite check (valide_au is null or valide_au > valide_du)
);

create table dictionnaire_correspondance (
    identifiant            uuid         primary key,
    entree_id              uuid         not null references dictionnaire_entree (identifiant),
    etablissement          varchar(32)  not null,
    nomenclature_valeur_id uuid         not null references valeur_referentiel (id),
    code                   varchar(60)  not null,
    libelle                varchar(200),
    valide_du              date         not null,
    valide_au              date,
    ajoutee_par            varchar(128) not null,
    ajoutee_a              timestamp    not null,
    constraint ck_dictionnaire_correspondance_validite check (valide_au is null or valide_au > valide_du)
);
create index ix_dictionnaire_correspondance_entree on dictionnaire_correspondance (etablissement, entree_id);

comment on table vue_de_rapport is 'Vue de rapport enregistrée par une personne, partagée ou non (critère 11.2 du Devis, ADR-0034); paramètres seulement, jamais de résultat.';
comment on column vue_de_rapport.identifiant is 'Identifiant de la vue.';
comment on column vue_de_rapport.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column vue_de_rapport.proprietaire is 'Compte auteur de la vue (compte_utilisateur.identifiant), seul à la modifier ou à la supprimer.';
comment on column vue_de_rapport.nom is 'Nom de la vue, unique pour son auteur.';
comment on column vue_de_rapport.code_rapport is 'Rapport rejoué (code du catalogue des rapports, GET /api/rapports).';
comment on column vue_de_rapport.periode_jours is 'Période glissante, en jours jusqu''à l''ouverture de la vue (1 à 460).';
comment on column vue_de_rapport.code_territoire is 'Territoire retenu (territoire.code); NULL pour tout l''établissement.';
comment on column vue_de_rapport.tri_colonne is 'Colonne déclarée du rapport sur laquelle trier; NULL sans tri.';
comment on column vue_de_rapport.tri_sens is 'Sens du tri : CROISSANT ou DECROISSANT; NULL sans tri.';
comment on column vue_de_rapport.partage is 'À qui la vue est montrée : PERSONNELLE, EQUIPE ou ETABLISSEMENT.';
comment on column vue_de_rapport.equipe_id is 'Équipe à laquelle la vue est partagée (equipe.identifiant); NULL hors du partage d''équipe.';
comment on column vue_de_rapport.creee_a is 'Instant de création (UTC).';
comment on column vue_de_rapport.modifiee_a is 'Instant de la dernière modification (UTC).';

comment on table vue_de_rapport_filtre is 'Filtres d''une vue de rapport enregistrée, dans l''ordre de leur saisie (critère 11.2).';
comment on column vue_de_rapport_filtre.vue_id is 'Vue (vue_de_rapport.identifiant).';
comment on column vue_de_rapport_filtre.rang is 'Rang du filtre dans la vue, à partir de 0.';
comment on column vue_de_rapport_filtre.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column vue_de_rapport_filtre.colonne is 'Colonne déclarée du rapport filtrée.';
comment on column vue_de_rapport_filtre.operateur is 'Comparaison : CONTIENT, EGAL, AU_MOINS ou AU_PLUS (ces deux derniers sur une colonne numérique).';
comment on column vue_de_rapport_filtre.valeur is 'Texte recherché ou nombre comparé.';

comment on table dictionnaire_entree is 'Fiche du dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : complète une valeur de référentiel sans la recopier.';
comment on column dictionnaire_entree.identifiant is 'Identifiant de la fiche.';
comment on column dictionnaire_entree.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column dictionnaire_entree.type_referentiel is 'Référentiel documenté : type-d-intervention ou service-offert.';
comment on column dictionnaire_entree.valeur_id is 'Valeur documentée (valeur_referentiel.id); son code, ses libellés et son code externe restent au référentiel.';
comment on column dictionnaire_entree.definition is 'Définition opérationnelle : ce qui est compté sous cette valeur, et ce qui ne l''est pas.';
comment on column dictionnaire_entree.unite_valeur_id is 'Unité de mesure (valeur_referentiel.id, type unite-de-mesure); NULL si non précisée.';
comment on column dictionnaire_entree.duree_normee_minutes is 'Durée normée d''une occurrence, en minutes (1 à 1440); NULL s''il n''y en a pas.';
comment on column dictionnaire_entree.valide_du is 'Premier jour de validité de la définition (calendrier de l''établissement).';
comment on column dictionnaire_entree.valide_au is 'Premier jour où la définition ne vaut plus; NULL si elle vaut encore.';
comment on column dictionnaire_entree.modifiee_par is 'Compte qui a modifié la fiche en dernier.';
comment on column dictionnaire_entree.modifiee_a is 'Instant de la dernière modification (UTC).';

comment on table dictionnaire_correspondance is 'Code d''une intervention ou d''un service dans une nomenclature externe, daté (critère 11.4); fermé, jamais réécrit.';
comment on column dictionnaire_correspondance.identifiant is 'Identifiant de la correspondance.';
comment on column dictionnaire_correspondance.entree_id is 'Fiche du dictionnaire (dictionnaire_entree.identifiant).';
comment on column dictionnaire_correspondance.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column dictionnaire_correspondance.nomenclature_valeur_id is 'Nomenclature externe (valeur_referentiel.id, type nomenclature-externe), p. ex. I-CLSC.';
comment on column dictionnaire_correspondance.code is 'Code dans la nomenclature.';
comment on column dictionnaire_correspondance.libelle is 'Libellé dans la nomenclature; NULL s''il n''est pas utile.';
comment on column dictionnaire_correspondance.valide_du is 'Premier jour de validité de la correspondance.';
comment on column dictionnaire_correspondance.valide_au is 'Premier jour où la correspondance ne vaut plus; NULL si elle vaut encore.';
comment on column dictionnaire_correspondance.ajoutee_par is 'Compte qui a ajouté la correspondance.';
comment on column dictionnaire_correspondance.ajoutee_a is 'Instant de l''ajout (UTC).';
