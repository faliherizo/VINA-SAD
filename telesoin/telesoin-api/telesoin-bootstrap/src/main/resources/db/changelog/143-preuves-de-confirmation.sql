--liquibase formatted sql

--changeset telesoin:143-preuves-de-confirmation
--comment Critère 7.6 du Devis (ADR-0103) : la preuve des mécanismes de confirmation à preuve — signature de l'usager scellée, constat de position, appel consigné —, conservée avec la version qu'elle accompagne, en ajout seul.
--
-- Une ligne par version d'un service rendu confirmée par un mécanisme à preuve; seule la partie de son mécanisme est
-- remplie (contraintes ci-dessous). Rien de la position relevée ne reste que le constat et la distance arrondie à
-- 50 m : les coordonnées de l'intervenant ne sont écrites nulle part. La signature de l'usager garde le récapitulatif
-- signé tel quel, le tracé vectoriel et le sceau du fournisseur de signature, qui n'a reçu que l'empreinte.
--
-- Porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de contrat et la destruction
-- ciblée d'un usager l'effacent (PerimetreDeLExport, PerimetreDeLaDestruction).
create table preuve_de_confirmation (
    version_id             uuid         primary key references service_rendu_version (identifiant),
    etablissement          varchar(32)  not null references etablissement (code),
    usager_id              uuid,
    mecanisme              varchar(32)  not null,
    signataire             varchar(200),
    qualite_du_signataire  varchar(16),
    trace                  text,
    recapitulatif          text,
    fournisseur            varchar(40),
    empreinte              varchar(64),
    sceau                  text,
    horodate               boolean,
    scelle_le              timestamp,
    constat_de_position    varchar(32),
    distance_metres        integer,
    tolerance_metres       integer,
    appele_le              timestamp,
    joint                  boolean,
    interlocuteur          varchar(100),
    issue                  varchar(500),
    constraint ck_preuve_de_confirmation_mecanisme check (mecanisme in ('SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION',
        'APPEL_DE_CONFIRMATION')),
    constraint ck_preuve_de_confirmation_signature check (mecanisme <> 'SIGNATURE_DE_L_USAGER' or (
        signataire is not null and qualite_du_signataire in ('USAGER', 'REPRESENTANT') and recapitulatif is not null
        and fournisseur is not null and empreinte is not null and horodate is not null and scelle_le is not null
        and (sceau is not null or not horodate))),
    constraint ck_preuve_de_confirmation_position check (mecanisme <> 'GEOLOCALISATION' or (
        constat_de_position in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE', 'PERMISSION_REFUSEE', 'POSITION_INDISPONIBLE',
            'PRECISION_INSUFFISANTE', 'LIEU_NON_LOCALISE') and tolerance_metres between 25 and 5000
        and ((constat_de_position in ('DANS_LA_ZONE', 'HORS_DE_LA_ZONE')) = (distance_metres is not null))
        and (distance_metres is null or (distance_metres >= 0 and mod(distance_metres, 50) = 0)))),
    constraint ck_preuve_de_confirmation_appel check (mecanisme <> 'APPEL_DE_CONFIRMATION' or (
        appele_le is not null and joint is not null and issue is not null and (joint = (interlocuteur is not null)))),
    constraint ck_preuve_de_confirmation_une_seule_partie check (
        (mecanisme = 'SIGNATURE_DE_L_USAGER' or (signataire is null and recapitulatif is null and sceau is null))
        and (mecanisme = 'GEOLOCALISATION' or (constat_de_position is null and distance_metres is null))
        and (mecanisme = 'APPEL_DE_CONFIRMATION' or (appele_le is null and issue is null)))
);
create index ix_preuve_de_confirmation_usager on preuve_de_confirmation (etablissement, usager_id);

-- Les trois mécanismes à preuve s'ajoutent à ceux qu'une version peut citer (089, 092).
alter table service_rendu_version drop constraint ck_service_rendu_version_mecanisme;
alter table service_rendu_version add constraint ck_service_rendu_version_mecanisme check (
    mecanisme in ('PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE', 'PAR_LE_PARTENAIRE', 'SIGNATURE_DE_L_USAGER',
        'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION'));

comment on table preuve_de_confirmation is 'Preuve d''un mécanisme de confirmation à preuve (critère 7.6 du Devis, ADR-0103) : signature de l''usager scellée, constat de position minimisé, ou appel consigné; une par version, en ajout seul.';
comment on column preuve_de_confirmation.version_id is 'Version du service rendu qu''elle accompagne (service_rendu_version.identifiant).';
comment on column preuve_de_confirmation.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column preuve_de_confirmation.usager_id is 'Usager de l''intervention, s''il y en a un (usager.identifiant).';
comment on column preuve_de_confirmation.mecanisme is 'Mécanisme prouvé : SIGNATURE_DE_L_USAGER, GEOLOCALISATION ou APPEL_DE_CONFIRMATION.';
comment on column preuve_de_confirmation.signataire is 'Nom de qui a signé, tel qu''il l''a dit ou tapé.';
comment on column preuve_de_confirmation.qualite_du_signataire is 'USAGER, ou REPRESENTANT quand l''usager ne peut signer.';
comment on column preuve_de_confirmation.trace is 'Tracé manuscrit, chemin vectoriel SVG (« M x y L x y … ») dans un cadre de 300 × 150; NULL si le signataire a tapé son nom.';
comment on column preuve_de_confirmation.recapitulatif is 'Récapitulatif du service signé, tel que signé : il cite l''empreinte du tracé.';
comment on column preuve_de_confirmation.fournisseur is 'Fournisseur de signature qui a scellé (interne ou vinasign, ADR-0093); seul lui vérifie le sceau.';
comment on column preuve_de_confirmation.empreinte is 'SHA-256 hexadécimal du récapitulatif, seule donnée transmise au fournisseur.';
comment on column preuve_de_confirmation.sceau is 'Signature CMS détachée (CAdES) encodée en base64; vide pour la signature authentifiée interne.';
comment on column preuve_de_confirmation.horodate is 'Vrai si le sceau porte un jeton d''horodatage RFC 3161 d''une autorité tierce.';
comment on column preuve_de_confirmation.scelle_le is 'Scellement (UTC).';
comment on column preuve_de_confirmation.constat_de_position is 'Constat de la position à la confirmation : DANS_LA_ZONE, HORS_DE_LA_ZONE, PERMISSION_REFUSEE, POSITION_INDISPONIBLE, PRECISION_INSUFFISANTE ou LIEU_NON_LOCALISE; jamais les coordonnées.';
comment on column preuve_de_confirmation.distance_metres is 'Distance au lieu de la prestation, arrondie à 50 m; NULL sans mesure.';
comment on column preuve_de_confirmation.tolerance_metres is 'Tolérance de l''établissement appliquée au constat, en mètres.';
comment on column preuve_de_confirmation.appele_le is 'Instant de l''appel de confirmation (UTC); qui a appelé est l''auteur de la version.';
comment on column preuve_de_confirmation.joint is 'Vrai si l''appel a joint quelqu''un.';
comment on column preuve_de_confirmation.interlocuteur is 'Qui a répondu, si l''appel a joint quelqu''un.';
comment on column preuve_de_confirmation.issue is 'Ce qu''il ressort de l''appel, ou ce qui s''est passé faute de joindre.';

--changeset telesoin:143-preuves-de-confirmation-postgres dbms:postgresql splitStatements:false
--comment ADR-0103 et ADR-0090 : preuves cloisonnées par établissement, en ajout seul imposé par la base (même fonction que les services rendus, Liquibase 089).
select telesoin_cloisonner('preuve_de_confirmation');

create trigger preuve_de_confirmation_ajout_seul before update or delete on preuve_de_confirmation
    for each row execute function services_rendus_en_ajout_seul();
create trigger preuve_de_confirmation_sans_troncature before truncate on preuve_de_confirmation
    for each statement execute function services_rendus_en_ajout_seul();
