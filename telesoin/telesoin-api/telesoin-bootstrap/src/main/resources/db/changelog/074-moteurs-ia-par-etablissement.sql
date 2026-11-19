--liquibase formatted sql

--changeset telesoin:074-moteurs-ia-par-etablissement
--comment Lot 15 (Devis 20.3, 21.1 à 21.4, ADR-0027) : moteur d'IA retenu par chaque établissement, daté, motivé, en ajout seul.
--
-- La plateforme offre des moteurs (configuration de l'exploitation, qui détient les secrets d'accès);
-- chaque établissement retient le sien, système par système. Une ligne par choix, jamais modifiée :
-- le moteur en vigueur un jour donné est celui du dernier choix entré en effet, et l'on sait toujours
-- qui l'a retenu, pourquoi et à partir de quand.
--
-- Aucune ligne ici, à dessein : sans choix, l'établissement est servi par les règles locales, comme
-- avant cette migration. En inscrire une pour un établissement existant serait affirmer une décision
-- qu'il n'a pas prise.
--
-- La table porte l'établissement : l'export complet l'emporte et la destruction de fin de contrat
-- l'efface sans classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction).

create table choix_moteur_ia (
    etablissement varchar(32)  not null references etablissement (code),
    systeme       varchar(60)  not null,
    saisi_a       timestamp    not null,
    moteur        varchar(60)  not null,
    effectif_du   date         not null,
    motif         varchar(500) not null,
    saisi_par     varchar(128) not null,
    primary key (etablissement, systeme, saisi_a)
);

comment on table choix_moteur_ia is 'Moteur d''IA retenu par l''établissement pour un système, daté et motivé, en ajout seul (Devis 20.3, ADR-0027).';
comment on column choix_moteur_ia.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column choix_moteur_ia.systeme is 'Système d''IA visé (assistant, guide, interpretation…), tel que la plateforme le déclare.';
comment on column choix_moteur_ia.saisi_a is 'Instant de la saisie (UTC).';
comment on column choix_moteur_ia.moteur is 'Clé du moteur retenu, parmi ceux que la plateforme offre (ex. interpretation-local).';
comment on column choix_moteur_ia.effectif_du is 'Premier jour, au calendrier de l''établissement, où le moteur sert.';
comment on column choix_moteur_ia.motif is 'Motif du choix (décision de l''organisme, retour aux règles locales…).';
comment on column choix_moteur_ia.saisi_par is 'Compte auteur du choix.';
