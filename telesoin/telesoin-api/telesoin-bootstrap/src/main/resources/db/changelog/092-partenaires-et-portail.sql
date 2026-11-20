--liquibase formatted sql

--changeset telesoin:092-partenaires-et-portail
--comment Lot I (critères 2.4 et 8.1 à 8.6 du Devis, ADR-0047) : répertoire des partenaires en versions, ententes de base, comptes rattachés, orientation vers un partenaire, mandats, messages et signalements; confirmation d'un service par le partenaire.
--
-- Le répertoire se tient en versions : modifier un partenaire, c'est inscrire une version de plus, avec ses
-- territoires, ses services et ses responsables. Une entente est immuable; une entente révisée en est une
-- nouvelle. Un compte rattaché, un mandat et un signalement admettent une seule mise à jour : leur retrait,
-- leur fin ou leur prise en charge. Messages en ajout seul.
--
-- Type, services et nature de signalement sont des valeurs de référentiel (valeur_referentiel, 037); les
-- territoires sont désignés par leur code (071). La demande, l'orientation, l'usager et l'équipe d'un mandat
-- ne sont que des identifiants, sans clé étrangère : le module des partenaires lit les demandes par leurs
-- ports. Chaque table porte l'établissement; mandats, messages et signalements portent aussi l'usager :
-- l'export complet les emporte, la destruction de fin de contrat et la destruction ciblée d'un usager les
-- effacent (PerimetreDeLExport, PerimetreDeLaDestruction).

create table partenaire (
    identifiant   uuid         primary key,
    etablissement varchar(32)  not null references etablissement (code),
    inscrit_par   varchar(128) not null,
    inscrit_le    timestamp    not null
);
create index ix_partenaire_etablissement on partenaire (etablissement);

create table partenaire_version (
    identifiant    uuid         primary key,
    partenaire_id  uuid         not null references partenaire (identifiant),
    etablissement  varchar(32)  not null references etablissement (code),
    numero         integer      not null,
    nom            varchar(200) not null,
    type_valeur_id uuid         not null references valeur_referentiel (id),
    adresse        varchar(300),
    telephone      varchar(40),
    courriel       varchar(200),
    capacite       integer,
    statut         varchar(16)  not null,
    motif_statut   varchar(500),
    auteur         varchar(128) not null,
    inscrite_le    timestamp    not null,
    constraint uq_partenaire_version unique (partenaire_id, numero),
    constraint ck_partenaire_version_numero check (numero >= 1),
    constraint ck_partenaire_version_contact check (telephone is not null or courriel is not null),
    constraint ck_partenaire_version_capacite check (capacite is null or capacite >= 1),
    constraint ck_partenaire_version_statut check (statut = 'ACTIF'
        or (statut = 'SUSPENDU' and motif_statut is not null))
);

create table partenaire_version_territoire (
    identifiant    uuid        primary key,
    version_id     uuid        not null references partenaire_version (identifiant),
    etablissement  varchar(32) not null references etablissement (code),
    territoire     varchar(64) not null,
    constraint uq_partenaire_version_territoire unique (version_id, territoire)
);

create table partenaire_version_service (
    identifiant       uuid        primary key,
    version_id        uuid        not null references partenaire_version (identifiant),
    etablissement     varchar(32) not null references etablissement (code),
    service_valeur_id uuid        not null references valeur_referentiel (id),
    constraint uq_partenaire_version_service unique (version_id, service_valeur_id)
);

create table partenaire_version_responsable (
    identifiant   uuid         primary key,
    version_id    uuid         not null references partenaire_version (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    rang          integer      not null,
    nom           varchar(200) not null,
    fonction      varchar(200),
    telephone     varchar(40),
    courriel      varchar(200),
    constraint uq_partenaire_version_responsable unique (version_id, rang),
    constraint ck_partenaire_version_responsable_contact check (telephone is not null or courriel is not null)
);

create table entente_partenaire (
    identifiant   uuid         primary key,
    partenaire_id uuid         not null references partenaire (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    reference     varchar(100) not null,
    debut         date         not null,
    fin           date,
    inscrite_par  varchar(128) not null,
    inscrite_le   timestamp    not null,
    constraint ck_entente_partenaire_periode check (fin is null or fin >= debut)
);
create index ix_entente_partenaire on entente_partenaire (etablissement, partenaire_id);

create table entente_partenaire_service (
    identifiant       uuid        primary key,
    entente_id        uuid        not null references entente_partenaire (identifiant),
    etablissement     varchar(32) not null references etablissement (code),
    service_valeur_id uuid        not null references valeur_referentiel (id),
    constraint uq_entente_partenaire_service unique (entente_id, service_valeur_id)
);

create table partenaire_compte (
    identifiant   uuid         primary key,
    partenaire_id uuid         not null references partenaire (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    compte        varchar(128) not null,
    rattache_par  varchar(128) not null,
    rattache_le   timestamp    not null,
    retire_par    varchar(128),
    retire_le     timestamp,
    motif_retrait varchar(500),
    constraint ck_partenaire_compte_retrait check ((retire_par is null and retire_le is null and motif_retrait is null)
        or (retire_par is not null and retire_le is not null and motif_retrait is not null))
);
create index ix_partenaire_compte on partenaire_compte (etablissement, compte);
create index ix_partenaire_compte_partenaire on partenaire_compte (etablissement, partenaire_id);

create table mandat_partenaire (
    identifiant       uuid         primary key,
    etablissement     varchar(32)  not null references etablissement (code),
    partenaire_id     uuid         not null references partenaire (identifiant),
    entente_id        uuid         not null references entente_partenaire (identifiant),
    orientation_id    uuid         not null,
    demande_id        uuid         not null,
    usager_id         uuid         not null,
    equipe_id         uuid         not null,
    service_valeur_id uuid         not null references valeur_referentiel (id),
    accepte_par       varchar(128) not null,
    confie_le         timestamp    not null,
    termine_par       varchar(128),
    termine_le        timestamp,
    motif_fin         varchar(500),
    constraint uq_mandat_partenaire_orientation unique (orientation_id),
    constraint ck_mandat_partenaire_fin check ((termine_par is null and termine_le is null and motif_fin is null)
        or (termine_par is not null and termine_le >= confie_le and motif_fin is not null))
);
create index ix_mandat_partenaire_partenaire on mandat_partenaire (etablissement, partenaire_id);
create index ix_mandat_partenaire_equipe on mandat_partenaire (etablissement, equipe_id);
create index ix_mandat_partenaire_usager on mandat_partenaire (etablissement, usager_id);

create table mandat_message (
    identifiant   uuid          primary key,
    mandat_id     uuid          not null references mandat_partenaire (identifiant),
    etablissement varchar(32)   not null references etablissement (code),
    usager_id     uuid          not null,
    auteur        varchar(128)  not null,
    cote          varchar(16)   not null,
    ecrit_le      timestamp     not null,
    texte         varchar(2000) not null,
    constraint ck_mandat_message_cote check (cote in ('ETABLISSEMENT', 'PARTENAIRE'))
);
create index ix_mandat_message on mandat_message (mandat_id, ecrit_le);

create table mandat_signalement (
    identifiant        uuid          primary key,
    mandat_id          uuid          not null references mandat_partenaire (identifiant),
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid          not null,
    nature_valeur_id   uuid          not null references valeur_referentiel (id),
    description        varchar(2000) not null,
    signale_par        varchar(128)  not null,
    signale_le         timestamp     not null,
    pris_en_charge_par varchar(128),
    pris_en_charge_le  timestamp,
    suite              varchar(2000),
    constraint ck_mandat_signalement_prise check (
        (pris_en_charge_par is null and pris_en_charge_le is null and suite is null)
        or (pris_en_charge_par is not null and pris_en_charge_le is not null and suite is not null))
);
create index ix_mandat_signalement on mandat_signalement (mandat_id, signale_le);

-- Orientation vers un partenaire (critère 2.4) : la forme prévue par 076, une colonne et une valeur de plus.
alter table demande_orientation add column destinataire_partenaire uuid;
alter table demande_orientation drop constraint ck_demande_orientation_destinataire;
alter table demande_orientation add constraint ck_demande_orientation_destinataire check (
    (destinataire_type = 'EQUIPE' and destinataire_equipe is not null and destinataire_partenaire is null)
    or (destinataire_type = 'PARTENAIRE' and destinataire_partenaire is not null and destinataire_equipe is null));
create index ix_demande_orientation_partenaire on demande_orientation (etablissement, destinataire_partenaire);

-- Confirmation d'un service par le partenaire (critère 8.5) : un mécanisme de plus (089, ADR-0043).
alter table service_rendu_version drop constraint ck_service_rendu_version_mecanisme;
alter table service_rendu_version add constraint ck_service_rendu_version_mecanisme check (
    mecanisme in ('PAR_L_INTERVENANT', 'SAISIE_ADMINISTRATIVE', 'PAR_LE_PARTENAIRE'));

comment on table partenaire is 'Partenaire ou prestataire au répertoire de l''établissement (critères 8.1 et 8.3 du Devis, ADR-0047); sa fiche est en versions.';
comment on column partenaire.identifiant is 'Identifiant du partenaire.';
comment on column partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire.inscrit_par is 'Compte qui a inscrit le partenaire.';
comment on column partenaire.inscrit_le is 'Instant de l''inscription (UTC).';

comment on table partenaire_version is 'Version de la fiche d''un partenaire (critère 8.1) : nom, type, coordonnées, capacité, statut; en ajout seul.';
comment on column partenaire_version.identifiant is 'Identifiant de la version.';
comment on column partenaire_version.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column partenaire_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version.numero is 'Numéro de la version : 1 à l''inscription, puis un de plus par modification.';
comment on column partenaire_version.nom is 'Nom du partenaire.';
comment on column partenaire_version.type_valeur_id is 'Type de prestataire : EÉSAD, RPA, RI, RTF, organisme, autre fournisseur (valeur_referentiel.id, type type-de-partenaire).';
comment on column partenaire_version.adresse is 'Adresse du partenaire, facultative.';
comment on column partenaire_version.telephone is 'Téléphone du partenaire; un téléphone ou un courriel est exigé.';
comment on column partenaire_version.courriel is 'Courriel du partenaire; un téléphone ou un courriel est exigé.';
comment on column partenaire_version.capacite is 'Nombre de mandats que le partenaire peut tenir en même temps, s''il l''a déclaré.';
comment on column partenaire_version.statut is 'ACTIF ou SUSPENDU; un partenaire suspendu ne reçoit plus d''orientation et son portail se ferme.';
comment on column partenaire_version.motif_statut is 'Motif de la suspension, obligatoire pour elle.';
comment on column partenaire_version.auteur is 'Compte qui a inscrit la version.';
comment on column partenaire_version.inscrite_le is 'Instant de l''inscription de la version (UTC).';

comment on table partenaire_version_territoire is 'Territoire desservi par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_territoire.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_territoire.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_territoire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_territoire.territoire is 'Code du territoire desservi (territoire.code).';

comment on table partenaire_version_service is 'Service offert par un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_service.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_service.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_service.service_valeur_id is 'Service offert (valeur_referentiel.id, type service-offert).';

comment on table partenaire_version_responsable is 'Responsable chez un partenaire, pour une version de sa fiche (critère 8.1); en ajout seul.';
comment on column partenaire_version_responsable.identifiant is 'Identifiant de la ligne.';
comment on column partenaire_version_responsable.version_id is 'Version de la fiche (partenaire_version.identifiant).';
comment on column partenaire_version_responsable.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_version_responsable.rang is 'Rang du responsable dans la fiche, à partir de 1.';
comment on column partenaire_version_responsable.nom is 'Nom du responsable.';
comment on column partenaire_version_responsable.fonction is 'Fonction du responsable, facultative.';
comment on column partenaire_version_responsable.telephone is 'Téléphone du responsable; un téléphone ou un courriel est exigé.';
comment on column partenaire_version_responsable.courriel is 'Courriel du responsable; un téléphone ou un courriel est exigé.';

comment on table entente_partenaire is 'Entente de base avec un partenaire (critère 8.3) : référence, période et services couverts; immuable, en ajout seul. Sans tarif (critère 9.x non modélisé).';
comment on column entente_partenaire.identifiant is 'Identifiant de l''entente.';
comment on column entente_partenaire.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column entente_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column entente_partenaire.reference is 'Référence de l''entente (numéro de contrat, de convention).';
comment on column entente_partenaire.debut is 'Premier jour de l''entente.';
comment on column entente_partenaire.fin is 'Dernier jour de l''entente; NULL si elle est sans terme connu.';
comment on column entente_partenaire.inscrite_par is 'Compte qui a inscrit l''entente.';
comment on column entente_partenaire.inscrite_le is 'Instant de l''inscription (UTC).';

comment on table entente_partenaire_service is 'Service couvert par une entente avec un partenaire (critère 8.3); en ajout seul.';
comment on column entente_partenaire_service.identifiant is 'Identifiant de la ligne.';
comment on column entente_partenaire_service.entente_id is 'Entente (entente_partenaire.identifiant).';
comment on column entente_partenaire_service.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column entente_partenaire_service.service_valeur_id is 'Service couvert (valeur_referentiel.id, type service-offert).';

comment on table partenaire_compte is 'Rattachement d''un compte à un partenaire, au nom duquel il agit au portail (critères 8.2 et 8.3); retiré une fois, motivé.';
comment on column partenaire_compte.identifiant is 'Identifiant du rattachement.';
comment on column partenaire_compte.partenaire_id is 'Partenaire (partenaire.identifiant).';
comment on column partenaire_compte.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column partenaire_compte.compte is 'Compte rattaché (compte_utilisateur.identifiant), porteur du rôle partenaire.';
comment on column partenaire_compte.rattache_par is 'Compte qui a fait le rattachement.';
comment on column partenaire_compte.rattache_le is 'Instant du rattachement (UTC).';
comment on column partenaire_compte.retire_par is 'Compte qui a retiré le rattachement; NULL tant qu''il est actif.';
comment on column partenaire_compte.retire_le is 'Instant du retrait (UTC).';
comment on column partenaire_compte.motif_retrait is 'Motif du retrait, obligatoire pour lui.';

comment on table mandat_partenaire is 'Mandat confié à un partenaire par l''acceptation d''une orientation (critères 2.4, 8.2 et 8.3) : son titre d''accès; prend fin une fois, motivé.';
comment on column mandat_partenaire.identifiant is 'Identifiant du mandat.';
comment on column mandat_partenaire.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_partenaire.partenaire_id is 'Partenaire mandaté (partenaire.identifiant).';
comment on column mandat_partenaire.entente_id is 'Entente qui couvre le service confié (entente_partenaire.identifiant).';
comment on column mandat_partenaire.orientation_id is 'Orientation acceptée (demande_orientation.identifiant), sans clé étrangère.';
comment on column mandat_partenaire.demande_id is 'Demande confiée (demande_service.identifiant), sans clé étrangère.';
comment on column mandat_partenaire.usager_id is 'Usager de la demande (usager.identifiant).';
comment on column mandat_partenaire.equipe_id is 'Équipe émettrice de l''orientation, qui suit le mandat (equipe.identifiant).';
comment on column mandat_partenaire.service_valeur_id is 'Service confié (valeur_referentiel.id, type service-offert).';
comment on column mandat_partenaire.accepte_par is 'Compte du partenaire qui a accepté l''orientation.';
comment on column mandat_partenaire.confie_le is 'Instant de l''acceptation (UTC), début du mandat.';
comment on column mandat_partenaire.termine_par is 'Compte qui a mis fin au mandat; NULL tant qu''il est en cours.';
comment on column mandat_partenaire.termine_le is 'Instant de la fin du mandat (UTC).';
comment on column mandat_partenaire.motif_fin is 'Motif de la fin du mandat, obligatoire pour elle.';

comment on table mandat_message is 'Message échangé sur un mandat entre l''établissement et le partenaire (critère 8.4); en ajout seul.';
comment on column mandat_message.identifiant is 'Identifiant du message.';
comment on column mandat_message.mandat_id is 'Mandat (mandat_partenaire.identifiant).';
comment on column mandat_message.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_message.usager_id is 'Usager du mandat (usager.identifiant).';
comment on column mandat_message.auteur is 'Compte auteur du message.';
comment on column mandat_message.cote is 'Côté de l''auteur : ETABLISSEMENT ou PARTENAIRE.';
comment on column mandat_message.ecrit_le is 'Instant du message (UTC).';
comment on column mandat_message.texte is 'Texte du message.';

comment on table mandat_signalement is 'Écart ou événement nécessitant un suivi, signalé par le partenaire sur un mandat (critère 8.5); pris en charge une fois.';
comment on column mandat_signalement.identifiant is 'Identifiant du signalement.';
comment on column mandat_signalement.mandat_id is 'Mandat (mandat_partenaire.identifiant).';
comment on column mandat_signalement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column mandat_signalement.usager_id is 'Usager du mandat (usager.identifiant).';
comment on column mandat_signalement.nature_valeur_id is 'Nature du signalement (valeur_referentiel.id, type nature-de-signalement-partenaire).';
comment on column mandat_signalement.description is 'Description de l''écart ou de l''événement.';
comment on column mandat_signalement.signale_par is 'Compte du partenaire qui a signalé.';
comment on column mandat_signalement.signale_le is 'Instant du signalement (UTC).';
comment on column mandat_signalement.pris_en_charge_par is 'Compte de l''établissement qui a pris le signalement en charge; NULL avant.';
comment on column mandat_signalement.pris_en_charge_le is 'Instant de la prise en charge (UTC).';
comment on column mandat_signalement.suite is 'Suite donnée par l''établissement, obligatoire à la prise en charge.';

comment on column demande_orientation.destinataire_type is 'Nature du destinataire : EQUIPE ou PARTENAIRE (ADR-0047).';
comment on column demande_orientation.destinataire_equipe is 'Équipe destinataire (equipe.identifiant); NULL pour un partenaire.';
comment on column demande_orientation.destinataire_partenaire is 'Partenaire destinataire (partenaire.identifiant), sans clé étrangère; NULL pour une équipe.';
comment on column service_rendu_version.mecanisme is 'Mécanisme de confirmation (critères 7.6 et 8.5) : PAR_L_INTERVENANT, SAISIE_ADMINISTRATIVE ou PAR_LE_PARTENAIRE.';

--changeset telesoin:092-partenaires-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 8.1 à 8.5 : versions de fiche, ententes et messages en ajout seul; rattachement, mandat et signalement clos une fois; orientation vers un partenaire répondue une fois; imposé par la base, seules les destructions consignées (FONC-S06) effacent.
create function partenaires_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and (destruction_de_fin_de_contrat_en_cours(old.etablissement)
            or destruction_d_usager_en_cours(old.etablissement, (to_jsonb(old) ->> 'usager_id')::uuid)) then
        return old;
    end if;
    raise exception 'Le répertoire des partenaires, ses ententes et les messages des mandats sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create function partenaires_clos_une_fois() returns trigger language plpgsql as $$
declare
    cloture text[];
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, (to_jsonb(old) ->> 'usager_id')::uuid) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        cloture := case tg_table_name
            when 'partenaire_compte' then array['retire_par', 'retire_le', 'motif_retrait']
            when 'mandat_partenaire' then array['termine_par', 'termine_le', 'motif_fin']
            else array['pris_en_charge_par', 'pris_en_charge_le', 'suite'] end;
        if (to_jsonb(old) ->> cloture[1]) is null and (to_jsonb(new) ->> cloture[1]) is not null
           and (to_jsonb(old) - cloture) = (to_jsonb(new) - cloture) then
            return new;
        end if;
    end if;
    raise exception 'Un rattachement de compte, un mandat ou un signalement se clôt une seule fois, sans être réécrit ni supprimé (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger partenaire_ajout_seul before update or delete on partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_sans_troncature before truncate on partenaire
    for each statement execute function partenaires_en_ajout_seul();
create trigger partenaire_version_ajout_seul before update or delete on partenaire_version
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_version_sans_troncature before truncate on partenaire_version
    for each statement execute function partenaires_en_ajout_seul();
create trigger partenaire_version_territoire_ajout_seul before update or delete on partenaire_version_territoire
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_version_territoire_sans_troncature before truncate on partenaire_version_territoire
    for each statement execute function partenaires_en_ajout_seul();
create trigger partenaire_version_service_ajout_seul before update or delete on partenaire_version_service
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_version_service_sans_troncature before truncate on partenaire_version_service
    for each statement execute function partenaires_en_ajout_seul();
create trigger partenaire_version_responsable_ajout_seul before update or delete on partenaire_version_responsable
    for each row execute function partenaires_en_ajout_seul();
create trigger partenaire_version_responsable_sans_troncature before truncate on partenaire_version_responsable
    for each statement execute function partenaires_en_ajout_seul();
create trigger entente_partenaire_ajout_seul before update or delete on entente_partenaire
    for each row execute function partenaires_en_ajout_seul();
create trigger entente_partenaire_sans_troncature before truncate on entente_partenaire
    for each statement execute function partenaires_en_ajout_seul();
create trigger entente_partenaire_service_ajout_seul before update or delete on entente_partenaire_service
    for each row execute function partenaires_en_ajout_seul();
create trigger entente_partenaire_service_sans_troncature before truncate on entente_partenaire_service
    for each statement execute function partenaires_en_ajout_seul();
create trigger mandat_message_ajout_seul before update or delete on mandat_message
    for each row execute function partenaires_en_ajout_seul();
create trigger mandat_message_sans_troncature before truncate on mandat_message
    for each statement execute function partenaires_en_ajout_seul();
create trigger partenaire_compte_clos_une_fois before update or delete on partenaire_compte
    for each row execute function partenaires_clos_une_fois();
create trigger partenaire_compte_sans_troncature before truncate on partenaire_compte
    for each statement execute function partenaires_clos_une_fois();
create trigger mandat_partenaire_clos_une_fois before update or delete on mandat_partenaire
    for each row execute function partenaires_clos_une_fois();
create trigger mandat_partenaire_sans_troncature before truncate on mandat_partenaire
    for each statement execute function partenaires_clos_une_fois();
create trigger mandat_signalement_clos_une_fois before update or delete on mandat_signalement
    for each row execute function partenaires_clos_une_fois();
create trigger mandat_signalement_sans_troncature before truncate on mandat_signalement
    for each statement execute function partenaires_clos_une_fois();

-- L'orientation (076) admet toujours la seule inscription de sa réponse : la colonne du partenaire rejoint ce
-- qui ne se réécrit pas.
create or replace function orientation_repondue_une_fois() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.statut = 'PROPOSEE' and new.statut <> 'PROPOSEE'
           and (new.identifiant, new.demande_id, new.etablissement, new.usager_id, new.equipe_emettrice,
                new.destinataire_type, new.destinataire_equipe, new.destinataire_partenaire, new.motif,
                new.proposee_par, new.proposee_a)
               is not distinct from
               (old.identifiant, old.demande_id, old.etablissement, old.usager_id, old.equipe_emettrice,
                old.destinataire_type, old.destinataire_equipe, old.destinataire_partenaire, old.motif,
                old.proposee_par, old.proposee_a) then
            return new;
        end if;
    end if;
    raise exception 'Une orientation reçoit une seule réponse, sans être réécrite ni supprimée : % refusé.', tg_op;
end;
$$;

comment on function partenaires_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des fiches de partenaires en versions, de leurs ententes et des messages des mandats (critères 8.1, 8.3 et 8.4), sauf la suppression par une destruction de fin de contrat ou d''usager en cours (FONC-S06).';
comment on function partenaires_clos_une_fois() is 'N''admet sur un rattachement de compte, un mandat ou un signalement de partenaire que l''inscription unique de sa clôture (retrait, fin, prise en charge; critères 8.2 à 8.5); la suppression seulement par une destruction en cours.';
