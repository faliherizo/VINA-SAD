--liquibase formatted sql

--changeset telesoin:087-signature-des-documents
--comment Lot A4 (critère 4.8 du Devis, ADR-0041) : règles de signature versionnées et datées; signature, cosignature et approbation des documents cliniques, en ajout seul.
--
-- Une règle est une suite de versions datées par type de document : la version en vigueur un jour donné
-- se lit sans rien réécrire, et aucune ne prend effet avant le jour de sa publication. Aucune règle n'est
-- semée : sans règle, la signature reste possible et rien d'autre n'est attendu.
--
-- Un document signé est une ligne qui fige son empreinte SHA-256 et la règle appliquée; chaque acte
-- (signature, cosignature, approbation, accordée ou refusée) est une ligne de plus. La clé (document,
-- étape) refuse qu'une seconde personne décide la même étape entre-temps; la clé (établissement, type,
-- document) refuse une seconde signature du même document. Le document lui-même n'est pas copié : il reste
-- dans sa table (plan_intervention_version, reponse_questionnaire), déjà en écriture seule.
--
-- Chaque table porte l'établissement; les tables de signature portent l'usager : l'export complet les
-- emporte, la destruction de fin de contrat les efface, la destruction ciblée d'un usager efface ses
-- signatures (PerimetreDeLExport, PerimetreDeLaDestruction). Aucune clé étrangère vers usager, comme 073
-- et 077.
create table regle_de_signature (
    identifiant       uuid         primary key,
    etablissement     varchar(32)  not null references etablissement (code),
    type_document     varchar(40)  not null,
    version           integer      not null,
    en_vigueur_le     date         not null,
    signature_requise boolean      not null,
    role_cosignataire varchar(40),
    role_approbateur  varchar(40),
    publiee_par       varchar(128) not null,
    publiee_le        timestamp    not null,
    motif             varchar(500) not null,
    constraint uq_regle_de_signature_rang unique (etablissement, type_document, version),
    constraint ck_regle_de_signature_version check (version >= 1),
    constraint ck_regle_de_signature_suite check (
        signature_requise or (role_cosignataire is null and role_approbateur is null))
);

comment on table regle_de_signature is 'Règles de signature des documents cliniques (Devis 4.8, ADR-0041) : une version datée par publication, par type de document et par établissement; en ajout seul.';
comment on column regle_de_signature.identifiant is 'Identifiant de la version.';
comment on column regle_de_signature.etablissement is 'Établissement qui configure la règle (etablissement.code).';
comment on column regle_de_signature.type_document is 'Type de document signable (code déclaré par sa source : version-de-plan, fiche-de-formulaire).';
comment on column regle_de_signature.version is 'Rang de la version pour ce type, à partir de 1.';
comment on column regle_de_signature.en_vigueur_le is 'Premier jour, au calendrier de l''établissement, où la version s''applique; jamais avant sa publication.';
comment on column regle_de_signature.signature_requise is 'Vrai si le document est attendu signé par son auteur.';
comment on column regle_de_signature.role_cosignataire is 'Code du rôle d''établissement qui cosigne après l''auteur; vide si aucune cosignature.';
comment on column regle_de_signature.role_approbateur is 'Code du rôle d''établissement qui approuve en dernier; vide si aucune approbation.';
comment on column regle_de_signature.publiee_par is 'Compte qui a publié la version.';
comment on column regle_de_signature.publiee_le is 'Publication (UTC).';
comment on column regle_de_signature.motif is 'Pourquoi la règle change.';

create table document_signe (
    identifiant       uuid         primary key,
    etablissement     varchar(32)  not null references etablissement (code),
    usager_id         uuid         not null,
    type_document     varchar(40)  not null,
    document          varchar(80)  not null,
    auteur            varchar(128) not null,
    titre             varchar(300) not null,
    empreinte         varchar(64)  not null,
    regle_version     integer      not null,
    signature_requise boolean      not null,
    role_cosignataire varchar(40),
    role_approbateur  varchar(40),
    constraint uq_document_signe unique (etablissement, type_document, document),
    constraint ck_document_signe_regle check (regle_version >= 0)
);
create index ix_document_signe_usager on document_signe (etablissement, usager_id);

comment on table document_signe is 'Document clinique signé par son auteur (Devis 4.8, ADR-0041) : empreinte du contenu et règle figées à la signature; une seule ligne par document; en ajout seul.';
comment on column document_signe.identifiant is 'Identifiant du dossier de signature.';
comment on column document_signe.etablissement is 'Établissement du document (etablissement.code).';
comment on column document_signe.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column document_signe.type_document is 'Type du document signé.';
comment on column document_signe.document is 'Identifiant du document dans sa source (version de plan : plan-vN; fiche : identifiant de la réponse).';
comment on column document_signe.auteur is 'Compte qui a établi et signé le document.';
comment on column document_signe.titre is 'Titre du document à la signature, pour la file à cosigner ou à approuver.';
comment on column document_signe.empreinte is 'SHA-256 hexadécimal de la forme canonique du contenu signé.';
comment on column document_signe.regle_version is 'Rang de la règle en vigueur à la signature; 0 si aucune n''était publiée.';
comment on column document_signe.signature_requise is 'Exigence de signature de la règle appliquée.';
comment on column document_signe.role_cosignataire is 'Rôle exigé pour la cosignature par la règle appliquée.';
comment on column document_signe.role_approbateur is 'Rôle exigé pour l''approbation par la règle appliquée.';

create table acte_de_signature (
    identifiant    uuid          primary key,
    document_signe uuid          not null references document_signe (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    etape          varchar(16)   not null,
    issue          varchar(16)   not null,
    signataire     varchar(128)  not null,
    nom            varchar(200)  not null,
    qualite        varchar(400)  not null,
    libelle_qualite varchar(1000) not null,
    profession     varchar(300),
    survenu_le     timestamp     not null,
    motif          varchar(1000),
    constraint uq_acte_de_signature_etape unique (document_signe, etape),
    constraint ck_acte_de_signature_etape check (etape in ('SIGNATURE', 'COSIGNATURE', 'APPROBATION')),
    constraint ck_acte_de_signature_issue check (issue in ('ACCORDEE', 'REFUSEE')),
    constraint ck_acte_de_signature_refus check (
        (issue = 'ACCORDEE') or (etape <> 'SIGNATURE' and motif is not null))
);
create index ix_acte_de_signature_usager on acte_de_signature (etablissement, usager_id);

comment on table acte_de_signature is 'Actes de signature d''un document (Devis 4.8, ADR-0041) : signature de l''auteur, cosignature et approbation, accordées ou refusées avec motif; une seule par étape; en ajout seul.';
comment on column acte_de_signature.identifiant is 'Identifiant de l''acte.';
comment on column acte_de_signature.document_signe is 'Dossier de signature (document_signe.identifiant).';
comment on column acte_de_signature.etablissement is 'Établissement du document (etablissement.code).';
comment on column acte_de_signature.usager_id is 'Usager du document (usager.identifiant, sans clé étrangère).';
comment on column acte_de_signature.etape is 'SIGNATURE, COSIGNATURE ou APPROBATION.';
comment on column acte_de_signature.issue is 'ACCORDEE, ou REFUSEE (cosignature ou approbation seulement, motif exigé).';
comment on column acte_de_signature.signataire is 'Compte qui a fait l''acte, après une preuve d''identité récente (ADR-0025).';
comment on column acte_de_signature.nom is 'Nom du signataire au moment de l''acte.';
comment on column acte_de_signature.qualite is 'Code(s) du rôle exercé : tous les rôles de l''auteur, ou le rôle exigé par la règle.';
comment on column acte_de_signature.libelle_qualite is 'Libellé(s) du rôle exercé au moment de l''acte.';
comment on column acte_de_signature.profession is 'Profession déclarée au profil au moment de l''acte, à titre de renseignement.';
comment on column acte_de_signature.survenu_le is 'Acte (UTC); montré au fuseau de l''établissement.';
comment on column acte_de_signature.motif is 'Motif d''un refus.';

--changeset telesoin:087-signature-des-documents-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 4.8 (ADR-0041) : règles et signatures en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
--
-- Les règles ne nomment aucun usager : seule la destruction de fin de contrat les efface. Les signatures
-- partent aussi avec l'usager dont la destruction est ordonnée. Sous H2 (profil de développement),
-- l'ajout seul n'est tenu que par le dépôt, qui n'offre ni modification ni suppression.
create function signatures_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
        -- La règle n'a pas de colonne usager_id : l'expression qui la lit n'est atteinte que pour les
        -- tables qui en ont une.
        if tg_table_name <> 'regle_de_signature' then
            if destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
                return old;
            end if;
        end if;
    end if;
    raise exception 'Les signatures et leurs règles sont en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

comment on function signatures_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des règles et actes de signature (Devis 4.8), sauf la suppression par une destruction sur instruction en cours (FONC-S06 pour les signatures d''un usager, FONC-S07).';

create trigger regle_de_signature_ajout_seul before update or delete on regle_de_signature
    for each row execute function signatures_en_ajout_seul();
create trigger regle_de_signature_sans_troncature before truncate on regle_de_signature
    for each statement execute function signatures_en_ajout_seul();
create trigger document_signe_ajout_seul before update or delete on document_signe
    for each row execute function signatures_en_ajout_seul();
create trigger document_signe_sans_troncature before truncate on document_signe
    for each statement execute function signatures_en_ajout_seul();
create trigger acte_de_signature_ajout_seul before update or delete on acte_de_signature
    for each row execute function signatures_en_ajout_seul();
create trigger acte_de_signature_sans_troncature before truncate on acte_de_signature
    for each statement execute function signatures_en_ajout_seul();
