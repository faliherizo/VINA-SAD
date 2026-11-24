--liquibase formatted sql

--changeset telesoin:134-sceaux-electroniques-des-signatures
--comment Critère 4.8 du Devis (ADR-0093) : le sceau électronique de chaque acte de signature accordé, conservé à côté de l'acte, en ajout seul.
--
-- Mode « empreinte » : le fournisseur (VinaSign, ou la signature authentifiée interne) n'a reçu que l'empreinte SHA-256
-- du contenu canonique; il rend une signature CMS détachée, horodatée RFC 3161, que Télésoin conserve ici. Le
-- document reste dans sa table; la preuve ne prouve rien sans lui, et inversement. Une ligne par acte : l'acte et
-- son sceau sont consignés dans la même transaction. Un acte antérieur à cette migration n'a pas de sceau.
--
-- Porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la
-- destruction ciblée d'un usager l'effacent (PerimetreDeLExport, PerimetreDeLaDestruction).
create table sceau_de_signature (
    acte_de_signature uuid         primary key references acte_de_signature (identifiant),
    etablissement     varchar(32)  not null references etablissement (code),
    usager_id         uuid         not null,
    fournisseur       varchar(40)  not null,
    empreinte         varchar(64)  not null,
    signature         text,
    horodate          boolean      not null,
    scelle_le         timestamp    not null,
    constraint ck_sceau_de_signature_horodate check (signature is not null or not horodate)
);
create index ix_sceau_de_signature_usager on sceau_de_signature (etablissement, usager_id);

comment on table sceau_de_signature is 'Sceau électronique de chaque acte de signature accordé (Devis 4.8, ADR-0093) : fournisseur, empreinte scellée, signature CMS détachée et horodatage; en ajout seul.';
comment on column sceau_de_signature.acte_de_signature is 'Acte scellé (acte_de_signature.identifiant).';
comment on column sceau_de_signature.etablissement is 'Établissement du document (etablissement.code).';
comment on column sceau_de_signature.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column sceau_de_signature.fournisseur is 'Fournisseur qui a scellé : interne (signature authentifiée) ou vinasign; seul lui vérifie le sceau.';
comment on column sceau_de_signature.empreinte is 'SHA-256 hexadécimal scellé : celui du contenu canonique à l''acte.';
comment on column sceau_de_signature.signature is 'Signature CMS détachée (CAdES), encodée en base64; vide pour la signature authentifiée interne.';
comment on column sceau_de_signature.horodate is 'Vrai si la signature porte un jeton d''horodatage RFC 3161 d''une autorité tierce.';
comment on column sceau_de_signature.scelle_le is 'Scellement (UTC).';

--changeset telesoin:134-sceaux-electroniques-des-signatures-postgres dbms:postgresql splitStatements:false
--comment ADR-0093 et ADR-0090 : sceaux cloisonnés par établissement, en ajout seul imposé par la base (même fonction que les actes, Liquibase 087).
select telesoin_cloisonner('sceau_de_signature');

create trigger sceau_de_signature_ajout_seul before update or delete on sceau_de_signature
    for each row execute function signatures_en_ajout_seul();
create trigger sceau_de_signature_sans_troncature before truncate on sceau_de_signature
    for each statement execute function signatures_en_ajout_seul();
