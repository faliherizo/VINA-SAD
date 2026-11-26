--liquibase formatted sql

--changeset telesoin:167-signatures-personnelles
--comment Critère 4.8 du Devis (ADR-0126) : signatures personnelles chez le fournisseur de signature (VinaSign), leurs preuves en ajout seul, et le journal des événements signés reçus.
--
-- Mode « empreinte » : le fournisseur n'a reçu que l'empreinte SHA-256 du contenu canonique et l'identité attestée de
-- la personne qui signe (sujet, méthodes d'authentification, instant de la dernière preuve). Aucun renseignement de
-- santé n'y est conservé. Le CMS horodaté de l'empreinte est le sceau de l'acte (sceau_de_signature, Liquibase 134).
--
-- Les trois tables portent l'établissement; les deux premières, l'usager : l'export complet les emporte, la
-- destruction de fin de contrat et la destruction ciblée d'un usager les effacent.
create table signature_personnelle (
    enveloppe       varchar(64)  primary key,
    fournisseur     varchar(40)  not null,
    etablissement   varchar(32)  not null references etablissement (code),
    usager_id       uuid         not null,
    type_document   varchar(60)  not null,
    document        varchar(120) not null,
    etape           varchar(20)  not null,
    empreinte       varchar(64)  not null,
    intervenant     varchar(120) not null,
    niveau          varchar(30)  not null,
    methodes        varchar(120) not null,
    authentifiee_a  timestamp    not null,
    etat            varchar(20)  not null,
    ouverte_le      timestamp    not null,
    close_le        timestamp,
    constraint ck_signature_personnelle_etape check (etape in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION')),
    constraint ck_signature_personnelle_etat check (etat in ('EN_COURS', 'SIGNEE', 'CONCLUE', 'REFUSEE', 'EXPIREE', 'ANNULEE')),
    constraint ck_signature_personnelle_close check ((etat in ('EN_COURS', 'SIGNEE')) = (close_le is null))
);
create index ix_signature_personnelle_document on signature_personnelle (etablissement, type_document, document, intervenant);
create index ix_signature_personnelle_usager on signature_personnelle (etablissement, usager_id);

comment on table signature_personnelle is 'Signature personnelle ouverte chez le fournisseur (Devis 4.8, ADR-0126) : ce qui a été demandé, et son état jusqu''à la consignation de l''acte.';
comment on column signature_personnelle.enveloppe is 'Identifiant de l''enveloppe chez le fournisseur.';
comment on column signature_personnelle.fournisseur is 'Fournisseur de signature personnelle (vinasign).';
comment on column signature_personnelle.etablissement is 'Établissement du document (etablissement.code).';
comment on column signature_personnelle.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column signature_personnelle.type_document is 'Type de document signable (ADR-0041).';
comment on column signature_personnelle.document is 'Identifiant du document dans sa source.';
comment on column signature_personnelle.etape is 'Étape demandée : SIGNATURE, COSIGNATURE ou APPROBATION.';
comment on column signature_personnelle.empreinte is 'SHA-256 hexadécimal du contenu canonique transmis au fournisseur.';
comment on column signature_personnelle.intervenant is 'Compte de la personne qui signe (sujet attesté).';
comment on column signature_personnelle.niveau is 'Niveau d''authentification exigé (référentiel du fournisseur : simple, renforce).';
comment on column signature_personnelle.methodes is 'Méthodes d''authentification attestées (amr, RFC 8176), séparées par une espace.';
comment on column signature_personnelle.authentifiee_a is 'Dernière preuve d''identité attestée (auth_time, UTC).';
comment on column signature_personnelle.etat is 'EN_COURS, SIGNEE (chez le fournisseur), CONCLUE (acte consigné), REFUSEE, EXPIREE ou ANNULEE.';
comment on column signature_personnelle.ouverte_le is 'Ouverture (UTC).';
comment on column signature_personnelle.close_le is 'Clôture (UTC); vide tant qu''elle attend.';

create table preuve_de_signature_personnelle (
    acte_de_signature      uuid         primary key references acte_de_signature (identifiant),
    etablissement          varchar(32)  not null references etablissement (code),
    usager_id              uuid         not null,
    fournisseur            varchar(40)  not null,
    enveloppe              varchar(64)  not null,
    signataire_fournisseur varchar(120) not null,
    niveau                 varchar(30)  not null,
    methodes               varchar(120) not null,
    authentifiee_a         timestamp    not null,
    signee_le              timestamp    not null
);
create index ix_preuve_de_signature_personnelle_usager on preuve_de_signature_personnelle (etablissement, usager_id);

comment on table preuve_de_signature_personnelle is 'Preuve de chaque acte signé en personne chez le fournisseur (Devis 4.8, ADR-0126); en ajout seul.';
comment on column preuve_de_signature_personnelle.acte_de_signature is 'Acte fondé (acte_de_signature.identifiant); son sceau CMS horodaté est dans sceau_de_signature.';
comment on column preuve_de_signature_personnelle.etablissement is 'Établissement du document (etablissement.code).';
comment on column preuve_de_signature_personnelle.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column preuve_de_signature_personnelle.fournisseur is 'Fournisseur de signature personnelle (vinasign).';
comment on column preuve_de_signature_personnelle.enveloppe is 'Enveloppe du fournisseur : son journal scellé atteste le signataire, le niveau et l''instant.';
comment on column preuve_de_signature_personnelle.signataire_fournisseur is 'Identifiant du signataire chez le fournisseur.';
comment on column preuve_de_signature_personnelle.niveau is 'Niveau d''authentification exigé et atteint.';
comment on column preuve_de_signature_personnelle.methodes is 'Méthodes d''authentification attestées (amr), séparées par une espace.';
comment on column preuve_de_signature_personnelle.authentifiee_a is 'Dernière preuve d''identité attestée (auth_time, UTC).';
comment on column preuve_de_signature_personnelle.signee_le is 'Signature chez le fournisseur (UTC).';

create table evenement_de_signature_recu (
    fournisseur    varchar(40)  not null,
    identifiant    varchar(64)  not null,
    type           varchar(60)  not null,
    enveloppe      varchar(64)  not null,
    etablissement  varchar(32)  references etablissement (code),
    recu_le        timestamp    not null,
    primary key (fournisseur, identifiant)
);

comment on table evenement_de_signature_recu is 'Journal des événements signés reçus des fournisseurs de signature (ADR-0126) : un par identifiant, ce qui rend la réception idempotente; aucun renseignement de santé.';
comment on column evenement_de_signature_recu.fournisseur is 'Fournisseur émetteur (vinasign).';
comment on column evenement_de_signature_recu.identifiant is 'Identifiant de l''événement chez le fournisseur.';
comment on column evenement_de_signature_recu.type is 'Type de l''événement chez le fournisseur (signer.signed, signer.declined…).';
comment on column evenement_de_signature_recu.enveloppe is 'Enveloppe désignée.';
comment on column evenement_de_signature_recu.etablissement is 'Établissement de la signature personnelle désignée; vide si l''enveloppe est inconnue de Télésoin.';
comment on column evenement_de_signature_recu.recu_le is 'Réception (UTC).';

--changeset telesoin:167-signatures-personnelles-postgres dbms:postgresql splitStatements:false
--comment ADR-0126 et ADR-0090 : tables cloisonnées par établissement; preuves en ajout seul (même fonction que les actes, Liquibase 087); journal des événements en ajout seul, sauf la destruction de fin de contrat.
-- Événements signés du fournisseur de signature : motif fournisseur-de-signature de l'inventaire, admis désormais par
-- les politiques (l'enveloppe désigne la signature avant que son établissement soit connu).
create or replace function telesoin_contournement_admis() returns boolean language sql stable parallel safe as $$
    select coalesce(current_setting('telesoin.contournement', true), '')
           in ('migration', 'amorcage', 'authentification', 'fin-de-contrat', 'exploitation', 'ordonnanceur',
               'appareil-inconnu', 'verification-d-unicite', 'fournisseur-de-signature')
$$;

select telesoin_cloisonner('signature_personnelle');
select telesoin_cloisonner('preuve_de_signature_personnelle');
select telesoin_cloisonner('evenement_de_signature_recu');

create trigger preuve_de_signature_personnelle_ajout_seul before update or delete on preuve_de_signature_personnelle
    for each row execute function signatures_en_ajout_seul();
create trigger preuve_de_signature_personnelle_sans_troncature before truncate on preuve_de_signature_personnelle
    for each statement execute function signatures_en_ajout_seul();

create function evenements_de_signature_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and old.etablissement is not null
            and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Le journal des événements de signature est en ajout seul : % refusé.', tg_op;
end;
$$;

comment on function evenements_de_signature_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature du journal des événements de signature reçus (ADR-0126), sauf la destruction de fin de contrat en cours.';

create trigger evenement_de_signature_recu_ajout_seul before update or delete on evenement_de_signature_recu
    for each row execute function evenements_de_signature_en_ajout_seul();
create trigger evenement_de_signature_recu_sans_troncature before truncate on evenement_de_signature_recu
    for each statement execute function evenements_de_signature_en_ajout_seul();
