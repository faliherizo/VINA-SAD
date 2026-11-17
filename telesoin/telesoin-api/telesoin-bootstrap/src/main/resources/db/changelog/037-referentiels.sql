--liquibase formatted sql

--changeset telesoin:037-referentiels
--comment DYN-03 / ADR-0006, ADR-0017, ADR-0004 : référentiels gérés par l'établissement.
--
-- Une valeur appartient à un établissement et à un type déclaré par le code. Elle ne se supprime
-- jamais : les données la référencent par son identifiant, avec une clé étrangère sans cascade, et
-- elle se désactive. Libellés et attributs sont en tables filles : ajouter une langue ou un attribut
-- ne demande aucune migration.

create table valeur_referentiel (
    id            uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    type_cle      varchar(60)  not null,
    code          varchar(40)  not null,
    parent_id     uuid         references valeur_referentiel (id),
    ordre         integer      not null,
    actif         boolean      not null,
    code_externe  varchar(60),
    constraint uq_valeur_referentiel_code unique (etablissement, type_cle, code)
);

create index idx_valeur_referentiel_type on valeur_referentiel (etablissement, type_cle);

create table libelle_referentiel (
    valeur_id uuid         not null references valeur_referentiel (id),
    langue    varchar(8)   not null,
    libelle   varchar(120) not null,
    primary key (valeur_id, langue)
);

create table attribut_referentiel (
    valeur_id uuid         not null references valeur_referentiel (id),
    cle       varchar(63)  not null,
    valeur    varchar(500) not null,
    primary key (valeur_id, cle)
);

--changeset telesoin:037-types-d-intervention-postgres dbms:postgresql
--comment Semence des types d'intervention (ex-énumération TypeIntervention) pour chaque établissement inscrit.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'type-d-intervention', s.code, null, s.ordre, true
from etablissement e
cross join (values
    ('APPEL_TELEPHONIQUE', 'Appel téléphonique', 0),
    ('MESSAGE_SECURISE', 'Message sécurisé', 1),
    ('VISITE_A_DOMICILE', 'Visite à domicile', 2),
    ('AJUSTEMENT_DE_PROTOCOLE', 'Ajustement du protocole ou des seuils', 3),
    ('ENSEIGNEMENT', 'Enseignement à l''usager ou au proche', 4),
    ('COORDINATION', 'Coordination avec un autre service', 5),
    ('SOUTIEN_TECHNIQUE', 'Soutien technique sur un appareil', 6),
    ('AUTRE', 'Autre', 7)
) as s (code, libelle, ordre);

--changeset telesoin:037-types-d-intervention-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'type-d-intervention', s.code, null, s.ordre, true
from etablissement e
cross join (values
    ('APPEL_TELEPHONIQUE', 'Appel téléphonique', 0),
    ('MESSAGE_SECURISE', 'Message sécurisé', 1),
    ('VISITE_A_DOMICILE', 'Visite à domicile', 2),
    ('AJUSTEMENT_DE_PROTOCOLE', 'Ajustement du protocole ou des seuils', 3),
    ('ENSEIGNEMENT', 'Enseignement à l''usager ou au proche', 4),
    ('COORDINATION', 'Coordination avec un autre service', 5),
    ('SOUTIEN_TECHNIQUE', 'Soutien technique sur un appareil', 6),
    ('AUTRE', 'Autre', 7)
) as s (code, libelle, ordre);

--changeset telesoin:037-libelles-et-notes
--comment Libellés français des types semés; les notes passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, 'fr-CA', s.libelle
from valeur_referentiel v
join (values
    ('APPEL_TELEPHONIQUE', 'Appel téléphonique', 0),
    ('MESSAGE_SECURISE', 'Message sécurisé', 1),
    ('VISITE_A_DOMICILE', 'Visite à domicile', 2),
    ('AJUSTEMENT_DE_PROTOCOLE', 'Ajustement du protocole ou des seuils', 3),
    ('ENSEIGNEMENT', 'Enseignement à l''usager ou au proche', 4),
    ('COORDINATION', 'Coordination avec un autre service', 5),
    ('SOUTIEN_TECHNIQUE', 'Soutien technique sur un appareil', 6),
    ('AUTRE', 'Autre', 7)
) as s (code, libelle, ordre) on s.code = v.code
where v.type_cle = 'type-d-intervention';

alter table note_intervention add column type_valeur_id uuid;

update note_intervention
set type_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = note_intervention.etablissement
      and v.type_cle = 'type-d-intervention'
      and v.code = note_intervention.type);

alter table note_intervention alter column type_valeur_id set not null;

alter table note_intervention add constraint fk_note_intervention_type
    foreign key (type_valeur_id) references valeur_referentiel (id);

alter table note_intervention drop column type;
