--liquibase formatted sql

--changeset telesoin:198-contacts-des-etablissements
--comment DYN-SA-01 (US-548, ADR-0148) : les contacts de l'organisme pour chaque établissement, tenus par l'exploitation.
--
-- Une fiche, non un registre : l'exploitation remplace la liste d'un bloc, le journal garde la trace de chaque mise à
-- jour (DYN-SA-09). La table porte l'établissement : l'export l'emporte et la destruction de fin de contrat l'efface
-- sans classement propre (PerimetreDeLExport, PerimetreDeLaDestruction).
create table contact_etablissement (
    etablissement varchar(32)  not null references etablissement (code),
    rang          integer      not null,
    fonction      varchar(80)  not null,
    nom           varchar(120) not null,
    courriel      varchar(254) not null,
    telephone     varchar(30),
    primary key (etablissement, rang),
    constraint ck_contact_etablissement_rang check (rang between 1 and 10)
);

comment on table contact_etablissement is 'Contacts de l''organisme pour l''établissement (DYN-SA-01, ADR-0148) : responsables du contrat, de la sécurité, de la protection des renseignements, contact technique; tenus par l''exploitation.';
comment on column contact_etablissement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column contact_etablissement.rang is 'Ordre du contact dans la liste saisie, de 1 à 10.';
comment on column contact_etablissement.fonction is 'Fonction du contact auprès de l''établissement, telle que l''organisme la nomme.';
comment on column contact_etablissement.nom is 'Nom du contact.';
comment on column contact_etablissement.courriel is 'Adresse de courriel professionnelle du contact.';
comment on column contact_etablissement.telephone is 'Téléphone professionnel du contact; vide s''il n''est pas donné.';

--changeset telesoin:198-contacts-des-etablissements-postgres dbms:postgresql
--comment DYN-SA-01 : cloisonnée par établissement (ADR-0090).
select telesoin_cloisonner('contact_etablissement');
