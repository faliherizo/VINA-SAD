--liquibase formatted sql

--changeset telesoin:132-archivage-semi-actif
--comment Devis 16.19 (ADR-0091, ADR-0092) : une version du calendrier dit « archiver » à l'échéance; le dossier échu, approuvé par une autre personne, est scellé dans un paquet d'archive (export ZIP ou FHIR R4, chiffré en OpenPGP s'il y a une clé du destinataire) déposé à l'entrepôt avec son empreinte SHA-256, et marqué archivé : en lecture seule, retiré des listes courantes.
--
-- Rien de ce qui existe ne change de sens : une règle, un élément d'épuration et un résultat existants détruisent,
-- comme avant (valeur par défaut DETRUIRE). S'ajoutent ce que dit la règle à l'échéance, ce que fait l'élément, une
-- issue ARCHIVE, et le registre des dossiers archivés, en ajout seul.
alter table regle_de_conservation add column a_l_echeance varchar(16) not null default 'DETRUIRE';
alter table regle_de_conservation add constraint ck_regle_de_conservation_a_l_echeance
    check (a_l_echeance in ('DETRUIRE', 'ARCHIVER'));
comment on column regle_de_conservation.a_l_echeance is 'Ce qui se fait à l''échéance : DETRUIRE, ou ARCHIVER le dossier de l''usager (conservation semi-active, ADR-0092).';

alter table element_d_epuration add column a_l_echeance varchar(16) not null default 'DETRUIRE';
alter table element_d_epuration add constraint ck_element_d_epuration_a_l_echeance
    check (a_l_echeance = 'DETRUIRE' or (a_l_echeance = 'ARCHIVER' and objet = 'DOSSIER_DE_L_USAGER'));
comment on column element_d_epuration.a_l_echeance is 'DETRUIRE, ou ARCHIVER pour le dossier d''un usager (ADR-0092) : un dossier à archiver n''ouvre jamais sa destruction.';

alter table resultat_d_epuration drop constraint ck_resultat_d_epuration_issue;
alter table resultat_d_epuration add constraint ck_resultat_d_epuration_issue
    check (issue in ('DETRUIT', 'ARCHIVE', 'EPARGNE', 'ECHEC'));
comment on column resultat_d_epuration.issue is 'DETRUIT, ARCHIVE (dossier scellé dans son paquet d''archive, ADR-0092), EPARGNE (gel posé, règle allongée, déjà détruit ou archivé) ou ECHEC (effacement annulé).';

create table element_archive (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    proposition    uuid          not null references proposition_d_epuration (identifiant),
    rang           integer       not null,
    nom_du_fichier varchar(255)  not null,
    format         varchar(16)   not null,
    taille         bigint        not null,
    empreinte      char(64)      not null,
    chiffre_pour   varchar(128),
    archive_par    varchar(128)  not null,
    archive_le     timestamp     not null,
    constraint uq_element_archive_usager unique (etablissement, usager_id),
    constraint ck_element_archive_rang check (rang >= 1),
    constraint ck_element_archive_format check (format in ('ARCHIVE', 'FHIR_R4')),
    constraint ck_element_archive_taille check (taille >= 1)
);

comment on table element_archive is 'Dossiers archivés, en conservation semi-active (Devis 16.19, ADR-0092) : le dossier de l''usager est en lecture seule, retiré des listes courantes, et se relit par son paquet scellé. En ajout seul; effacé avec l''usager ou l''établissement.';
comment on column element_archive.identifiant is 'Identifiant du paquet d''archive; aussi sa clé à l''entrepôt des documents de l''usager.';
comment on column element_archive.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column element_archive.usager_id is 'Usager dont le dossier est archivé (usager.identifiant).';
comment on column element_archive.proposition is 'Épuration approuvée qui a ordonné l''archivage (proposition_d_epuration.identifiant).';
comment on column element_archive.rang is 'Rang de l''élément dans cette épuration; le résultat du même rang au rapport nomme le paquet.';
comment on column element_archive.nom_du_fichier is 'Nom du paquet au téléchargement, sans nom ni NAM de l''usager (.gpg s''il est chiffré).';
comment on column element_archive.format is 'Format de l''export du dossier : ARCHIVE (ZIP) ou FHIR_R4 (ADR-0088).';
comment on column element_archive.taille is 'Taille du paquet remis, en octets.';
comment on column element_archive.empreinte is 'Empreinte SHA-256, en hexadécimal, des octets remis (chiffrés s''ils le sont); revérifiée à chaque relecture.';
comment on column element_archive.chiffre_pour is 'Empreinte de la clé OpenPGP du destinataire pour laquelle le paquet est chiffré (ADR-0083); NULL : paquet en clair.';
comment on column element_archive.archive_par is 'Compte qui a approuvé l''épuration, et donc exécuté l''archivage.';
comment on column element_archive.archive_le is 'Instant de l''archivage (UTC).';

--changeset telesoin:132-archivage-semi-actif-postgres dbms:postgresql splitStatements:false
--comment Devis 16.19 (ADR-0092) : le registre des dossiers archivés est en ajout seul; il ne cède qu'aux destructions consignées de l'usager ou de l'établissement.
create function archives_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, old.usager_id)) then
        return old;
    end if;
    raise exception 'Le registre des dossiers archivés est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

comment on function archives_en_ajout_seul() is 'Registre des dossiers archivés en ajout seul (ADR-0092) : un archivage ne se défait pas; seules les destructions consignées, de l''usager ou de l''établissement, l''effacent.';

create trigger element_archive_ajout_seul before update or delete on element_archive
    for each row execute function archives_en_ajout_seul();
create trigger element_archive_sans_troncature before truncate on element_archive
    for each statement execute function archives_en_ajout_seul();

-- Cloisonnement par établissement (ADR-0090) : toute table nouvelle portant « etablissement » reçoit la politique.
select telesoin_cloisonner('element_archive');
