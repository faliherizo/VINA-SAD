--liquibase formatted sql

--changeset telesoin:208-signatures-de-notes-hors-ligne
--comment Addenda 1, Q24 (critères 4.8, 6.8 et 6.9 du Devis, ADR-0171) : l'attestation d'une note d'intervention signée hors ligne, conservée avec la note; en ajout seul.
--
-- L'appareil fige, à la signature, le compte du signataire, l'instant de son horloge et l'empreinte SHA-256 du
-- contenu canonique de la note. Le serveur recalcule l'empreinte à la réception et refuse le lot si elle diffère;
-- l'attestation ne s'écrit qu'ensuite, dans la transaction qui consigne la note. Une note a au plus une attestation.
--
-- L'instant de l'appareil est déclaré, non sûr : il est gardé tel quel à côté de l'instant de réception du serveur.
-- La note et l'occurrence ne sont que des identifiants : la tournée ne lit pas les tables du dossier.
--
-- La table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la
-- destruction ciblée d'un usager l'effacent sans classement particulier (PerimetreDeLExport,
-- PerimetreDeLaDestruction).
create table signature_de_note_hors_ligne (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid          not null,
    note_id            uuid          not null,
    identifiant_client uuid          not null,
    signataire         varchar(128)  not null,
    signee_a           timestamp     not null,
    empreinte          varchar(64)   not null,
    recue_a            timestamp     not null,
    constraint uq_signature_de_note_hors_ligne_note unique (etablissement, note_id),
    constraint ck_signature_de_note_hors_ligne_empreinte check (char_length(empreinte) = 64)
);
create index ix_signature_de_note_hors_ligne_usager on signature_de_note_hors_ligne (etablissement, usager_id);

comment on table signature_de_note_hors_ligne is 'Attestation d''une note d''intervention signée hors ligne sur l''appareil de l''intervenant, vérifiée à la synchronisation (addenda 1 Q24, ADR-0171); une par note, en ajout seul.';
comment on column signature_de_note_hors_ligne.identifiant is 'Identifiant de l''attestation.';
comment on column signature_de_note_hors_ligne.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column signature_de_note_hors_ligne.usager_id is 'Usager de la note (usager.identifiant), sans clé étrangère.';
comment on column signature_de_note_hors_ligne.note_id is 'Note d''intervention signée (note_intervention.identifiant), sans clé étrangère.';
comment on column signature_de_note_hors_ligne.identifiant_client is 'Identifiant de la saisie de terrain qui a porté la note (operation_de_terrain.identifiant_client).';
comment on column signature_de_note_hors_ligne.signataire is 'Compte qui a signé sur l''appareil (compte_utilisateur.identifiant); toujours celui qui a transmis la note.';
comment on column signature_de_note_hors_ligne.signee_a is 'Instant de la signature selon l''horloge de l''appareil (UTC) : déclaré, borné à la réception, non sûr.';
comment on column signature_de_note_hors_ligne.empreinte is 'Empreinte SHA-256, en hexadécimal minuscule, du contenu canonique signé (forme telesoin/note-hors-ligne/v1).';
comment on column signature_de_note_hors_ligne.recue_a is 'Instant de la réception par le serveur (UTC) : la note a été signée au plus tard à cet instant.';

--changeset telesoin:208-signatures-de-notes-hors-ligne-postgres dbms:postgresql
--comment ADR-0171 : l'attestation est en ajout seul, comme le journal des saisies de terrain; seules les destructions consignées (FONC-S06, FONC-S07) l'effacent. Cloisonnée par établissement (ADR-0090).
create trigger signature_de_note_hors_ligne_ajout_seul before update or delete on signature_de_note_hors_ligne
    for each row execute function operations_de_terrain_en_ajout_seul();
create trigger signature_de_note_hors_ligne_sans_troncature before truncate on signature_de_note_hors_ligne
    for each statement execute function operations_de_terrain_en_ajout_seul();
select telesoin_cloisonner('signature_de_note_hors_ligne');
