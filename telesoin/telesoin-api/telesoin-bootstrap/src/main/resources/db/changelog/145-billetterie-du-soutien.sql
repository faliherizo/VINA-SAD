--liquibase formatted sql

--changeset telesoin:145-billetterie-du-soutien
--comment Devis 14.1, 14.2, 13.8 (ADR-0105) : billetterie du soutien — demandes numérotées SOU-AAAA-NNNNNN, suivies jusqu'à leur fermeture par un historique en ajout seul; les alertes P1 et P2 de la supervision en ouvrent d'elles-mêmes.
--
-- L'état, la priorité et les instants de prise en charge et de résolution se déduisent de l'historique : aucune
-- colonne d'état ne se met à jour. Une demande de la supervision n'a pas d'établissement (l'incident est celui de la
-- plateforme) : elle est commune, lisible de tous sous la sécurité au niveau des lignes, et ne s'écrit que sous le
-- contournement « exploitation » (ADR-0090).
create table billet_de_soutien (
    identifiant          uuid           primary key,
    numero               varchar(16)    not null,
    etablissement        varchar(32)    references etablissement (code),
    categorie            varchar(16)    not null,
    objet                varchar(200)   not null,
    description          varchar(4000)  not null,
    gravite_declaree     varchar(2)     not null,
    ouvert_a             timestamp      not null,
    incident_empreinte   varchar(64),
    incident_debut_a     timestamp,
    incident_alerte      varchar(128),
    incident_resume      varchar(1000),
    constraint uq_billet_de_soutien_numero unique (numero),
    constraint ck_billet_de_soutien_numero check (numero ~ '^SOU-[0-9]{4}-[0-9]{6}$'),
    constraint ck_billet_de_soutien_categorie check (categorie in ('UTILISATION', 'ANOMALIE', 'INCIDENT', 'SECURITE')),
    constraint ck_billet_de_soutien_gravite check (gravite_declaree in ('P1', 'P2', 'P3', 'P4')),
    constraint ck_billet_de_soutien_origine check (
        (etablissement is not null and incident_empreinte is null and incident_debut_a is null
            and incident_alerte is null)
        or (etablissement is null and incident_empreinte is not null and incident_debut_a is not null
            and incident_alerte is not null))
);
create index ix_billet_de_soutien_etablissement on billet_de_soutien (etablissement, ouvert_a);
create index ix_billet_de_soutien_ouvert_a on billet_de_soutien (ouvert_a);
create index ix_billet_de_soutien_incident on billet_de_soutien (incident_empreinte);

create table evenement_de_billet (
    identifiant    uuid           primary key,
    billet         uuid           not null references billet_de_soutien (identifiant),
    etablissement  varchar(32)    references etablissement (code),
    rang           integer        not null,
    nature         varchar(32)    not null,
    auteur         varchar(128)   not null,
    survenu_a      timestamp      not null,
    texte          varchar(4000)  not null,
    interne        boolean        not null,
    priorite       varchar(2),
    constraint uq_evenement_de_billet_rang unique (billet, rang),
    constraint ck_evenement_de_billet_rang check (rang >= 0),
    constraint ck_evenement_de_billet_nature check (nature in ('OUVERTURE', 'QUALIFICATION', 'PRISE_EN_CHARGE',
        'COMMENTAIRE', 'RESOLUTION', 'FERMETURE', 'REOUVERTURE', 'RATTACHEMENT_D_INCIDENT',
        'RETABLISSEMENT_D_INCIDENT')),
    constraint ck_evenement_de_billet_priorite check ((nature = 'QUALIFICATION' and priorite in ('P1', 'P2', 'P3', 'P4'))
        or (nature <> 'QUALIFICATION' and priorite is null)),
    constraint ck_evenement_de_billet_interne check (not interne or nature = 'COMMENTAIRE')
);

-- Le rang de l'année : une ligne par année, incrémentée sous verrou de ligne par chaque ouverture. Table de la
-- plateforme, sans établissement : les numéros sont uniques sur toute la plateforme.
create table compteur_de_billets (
    annee    integer  primary key,
    dernier  integer  not null,
    constraint ck_compteur_de_billets_annee check (annee between 2000 and 9999),
    constraint ck_compteur_de_billets_dernier check (dernier between 1 and 999999)
);

comment on table billet_de_soutien is 'Demandes de soutien (Devis 14.1, 14.2; ADR-0105) : numéro de référence, origine et saisie du demandeur, ou alerte de la supervision; l''état se lit dans evenement_de_billet. En ajout seul.';
comment on column billet_de_soutien.identifiant is 'Identifiant de la demande.';
comment on column billet_de_soutien.numero is 'Numéro de référence remis au demandeur : SOU-AAAA-NNNNNN, unique sur la plateforme.';
comment on column billet_de_soutien.etablissement is 'Établissement du demandeur (etablissement.code); NULL pour une demande ouverte par la supervision.';
comment on column billet_de_soutien.categorie is 'UTILISATION, ANOMALIE, INCIDENT ou SECURITE (processus de soutien, 12 § 1).';
comment on column billet_de_soutien.objet is 'Objet court, écrit par le demandeur.';
comment on column billet_de_soutien.description is 'Description du problème, écrite par le demandeur; ne doit contenir aucun renseignement de santé.';
comment on column billet_de_soutien.gravite_declaree is 'Gravité perçue par le demandeur, P1 à P4 (Contrat 10.19.01); la priorité est celle de la qualification.';
comment on column billet_de_soutien.ouvert_a is 'Instant de la réception (UTC), départ du délai de prise en charge.';
comment on column billet_de_soutien.incident_empreinte is 'Empreinte de l''alerte d''Alertmanager à l''origine de la demande (signal_d_alerte.empreinte); NULL pour une demande d''une personne.';
comment on column billet_de_soutien.incident_debut_a is 'Début de l''alerte d''origine (UTC).';
comment on column billet_de_soutien.incident_alerte is 'Nom de la règle d''alerte d''origine.';
comment on column billet_de_soutien.incident_resume is 'Résumé de la règle d''alerte d''origine.';
comment on table evenement_de_billet is 'Historique des demandes de soutien (ADR-0105) : ouverture, qualification, prise en charge, commentaires publics ou internes, résolution, fermeture, réouverture, faits de la supervision. En ajout seul.';
comment on column evenement_de_billet.identifiant is 'Identifiant du fait.';
comment on column evenement_de_billet.billet is 'Demande (billet_de_soutien.identifiant).';
comment on column evenement_de_billet.etablissement is 'Établissement de la demande, recopié pour le cloisonnement; NULL pour une demande de la supervision.';
comment on column evenement_de_billet.rang is 'Rang du fait dans l''historique, à partir de 0; deux gestes simultanés sur une même demande se heurtent à l''unicité.';
comment on column evenement_de_billet.nature is 'Nature du fait.';
comment on column evenement_de_billet.auteur is 'Compte qui a fait le geste, ou « supervision ».';
comment on column evenement_de_billet.survenu_a is 'Instant du fait (UTC).';
comment on column evenement_de_billet.texte is 'Commentaire, solution appliquée ou motif de réouverture; vide pour les autres faits.';
comment on column evenement_de_billet.interne is 'Vrai pour une note du soutien que le demandeur ne lit pas.';
comment on column evenement_de_billet.priorite is 'Niveau attribué par une qualification (P1 à P4); NULL pour les autres faits.';
comment on table compteur_de_billets is 'Dernier rang attribué par année aux numéros de référence des demandes de soutien (ADR-0105).';
comment on column compteur_de_billets.annee is 'Année de l''ouverture.';
comment on column compteur_de_billets.dernier is 'Dernier rang attribué cette année.';

--changeset telesoin:145-billetterie-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Devis 14.1, 14.2 (ADR-0105) : demandes et historique en ajout seul; seule la destruction consignée de fin de contrat de l'établissement les efface; cloisonnement par établissement (ADR-0090).
create function billetterie_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and old.etablissement is not null
            and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'La billetterie du soutien est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

comment on function billetterie_en_ajout_seul() is 'Billetterie du soutien en ajout seul (ADR-0105) : une demande et son historique ne se modifient ni ne s''effacent; seule la destruction de fin de contrat de l''établissement les efface.';

create trigger billet_de_soutien_ajout_seul before update or delete on billet_de_soutien
    for each row execute function billetterie_en_ajout_seul();
create trigger billet_de_soutien_sans_troncature before truncate on billet_de_soutien
    for each statement execute function billetterie_en_ajout_seul();
create trigger evenement_de_billet_ajout_seul before update or delete on evenement_de_billet
    for each row execute function billetterie_en_ajout_seul();
create trigger evenement_de_billet_sans_troncature before truncate on evenement_de_billet
    for each statement execute function billetterie_en_ajout_seul();

-- Cloisonnement par établissement (ADR-0090) : toute table nouvelle portant « etablissement » reçoit la politique.
select telesoin_cloisonner('billet_de_soutien');
select telesoin_cloisonner('evenement_de_billet');
