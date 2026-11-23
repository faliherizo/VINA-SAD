--liquibase formatted sql

--changeset telesoin:107-interfaces-hl7
--comment Critères 19.3 à 19.6, 19.12 et 5.4 du Devis (ADR-0063) : journal des messages d'interface HL7 v2 (provenance, contenu chiffré, traitements en ajout seul) et changements de situation reçus des systèmes sources, avec leur décision.

create table message_d_interface (
    identifiant             uuid          primary key,
    etablissement           varchar(32)   not null references etablissement (code),
    flux                    varchar(64)   not null,
    direction               varchar(8)    not null,
    source                  varchar(199)  not null,
    type_de_message         varchar(64)   not null,
    identifiant_de_message  varchar(199)  not null,
    version                 varchar(16)   not null,
    date_du_message         timestamp,
    recu_le                 timestamp     not null,
    empreinte               char(64)      not null,
    contenu                 bytea         not null,
    constraint uq_message_d_interface_provenance unique (etablissement, flux, source, identifiant_de_message),
    constraint ck_message_d_interface_direction check (direction in ('ENTRANT', 'SORTANT'))
);
create index ix_message_d_interface_recu on message_d_interface (etablissement, recu_le desc);

create table traitement_de_message (
    message_id     uuid          not null references message_d_interface (identifiant),
    rang           integer       not null,
    etablissement  varchar(32)   not null,
    statut         varchar(16)   not null,
    accuse         char(2)       not null,
    code_d_erreur  varchar(8),
    segment        varchar(8)    not null,
    description    varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    primary key (message_id, rang),
    constraint ck_traitement_de_message_statut check (statut in ('TRAITE', 'EN_ERREUR', 'REJETE', 'DOUBLON')),
    constraint ck_traitement_de_message_accuse check (accuse in ('AA', 'AE', 'AR'))
);

create table changement_de_situation (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    usager_id      uuid          not null,
    nature         varchar(32)   not null,
    survenue       timestamp     not null,
    message_id     uuid          not null,
    source         varchar(199)  not null,
    signale_le     timestamp     not null,
    constraint ck_changement_de_situation_nature check (nature in ('HOSPITALISATION', 'HEBERGEMENT', 'DECES',
        'RETOUR_A_DOMICILE'))
);
create index ix_changement_de_situation_usager on changement_de_situation (etablissement, usager_id);
create index ix_changement_de_situation_signale on changement_de_situation (etablissement, signale_le);

create table decision_sur_changement (
    changement_id  uuid          primary key references changement_de_situation (identifiant),
    etablissement  varchar(32)   not null,
    usager_id      uuid          not null,
    issue          varchar(16)   not null,
    suspension_id  uuid,
    motif          varchar(500)  not null,
    par            varchar(128)  not null,
    le             timestamp     not null,
    constraint ck_decision_sur_changement_issue check (issue in ('SUSPENDU', 'ECARTE')),
    constraint ck_decision_sur_changement_suspension check ((issue = 'SUSPENDU') = (suspension_id is not null))
);

comment on table message_d_interface is 'Message d''interface HL7 v2 reçu ou émis (critères 19.4 et 19.5, ADR-0063) : provenance tirée de l''en-tête MSH, contenu chiffré par la clé de l''établissement, empreinte; en ajout seul. La provenance est unique : un message réémis est un doublon ou une reprise, jamais un second message.';
comment on column message_d_interface.identifiant is 'Identifiant du message au journal.';
comment on column message_d_interface.etablissement is 'Établissement propriétaire de la donnée (etablissement.code), celui du flux.';
comment on column message_d_interface.flux is 'Code du flux déclaré à l''installation (telesoin.interfaces.hl7.flux).';
comment on column message_d_interface.direction is 'ENTRANT (reçu d''un système du réseau) ou SORTANT (émis vers lui).';
comment on column message_d_interface.source is 'Application émettrice (MSH-3), ou « inconnue » pour un message illisible.';
comment on column message_d_interface.type_de_message is 'Type et événement (MSH-9), par exemple ADT^A01; vide pour un message illisible.';
comment on column message_d_interface.identifiant_de_message is 'Identifiant de contrôle (MSH-10), clé d''idempotence avec le flux et la source.';
comment on column message_d_interface.version is 'Version HL7 déclarée (MSH-12).';
comment on column message_d_interface.date_du_message is 'Horodatage du message (MSH-7), au fuseau de l''établissement à défaut de décalage (UTC).';
comment on column message_d_interface.recu_le is 'Instant de réception (UTC).';
comment on column message_d_interface.empreinte is 'Empreinte SHA-256 du message reçu, en clair : un même identifiant pour un autre contenu est refusé.';
comment on column message_d_interface.contenu is 'Message reçu, chiffré par la clé de l''établissement (ADR-0060) : il nomme des usagers.';
comment on table traitement_de_message is 'Traitements d''un message d''interface, en ajout seul (critères 19.4 à 19.6) : statut, accusé rendu, code d''erreur de la table HL7 0357 et segment en cause, description, auteur. Le statut du message est celui du dernier traitement qui n''est pas un doublon.';
comment on column traitement_de_message.message_id is 'Message traité (message_d_interface.identifiant).';
comment on column traitement_de_message.rang is 'Rang du traitement, à partir de 1 (la réception).';
comment on column traitement_de_message.etablissement is 'Établissement propriétaire de la donnée.';
comment on column traitement_de_message.statut is 'TRAITE, EN_ERREUR, REJETE ou DOUBLON (réception de plus, sans retraitement).';
comment on column traitement_de_message.accuse is 'Accusé HL7 rendu (MSA-1) : AA, AE ou AR.';
comment on column traitement_de_message.code_d_erreur is 'Code d''erreur de la table HL7 0357 (ERR), absent si traité.';
comment on column traitement_de_message.segment is 'Segment en cause (ERR), vide s''il s''agit du message entier.';
comment on column traitement_de_message.description is 'Ce que le traitement a produit, ou quoi corriger; jamais d''identifiant d''usager.';
comment on column traitement_de_message.par is 'systeme à la réception ou à une réémission; sinon le compte qui a repris le message.';
comment on column traitement_de_message.le is 'Instant du traitement (UTC).';
comment on table changement_de_situation is 'Changement de situation d''un usager reçu d''un système source autorisé (critère 5.4, ADR-0063) : hospitalisation, hébergement, décès ou retour à domicile; une alerte à l''équipe, en ajout seul.';
comment on column changement_de_situation.identifiant is 'Identifiant du changement.';
comment on column changement_de_situation.etablissement is 'Établissement propriétaire de la donnée.';
comment on column changement_de_situation.usager_id is 'Usager rapproché par son identifiant source (usager.identifiant).';
comment on column changement_de_situation.nature is 'HOSPITALISATION, HEBERGEMENT, DECES ou RETOUR_A_DOMICILE.';
comment on column changement_de_situation.survenue is 'Quand c''est survenu selon le message (EVN-6, PV1-44/45, PID-29), sinon sa réception (UTC).';
comment on column changement_de_situation.message_id is 'Message qui l''a dit (message_d_interface.identifiant).';
comment on column changement_de_situation.source is 'Application émettrice du message (MSH-3).';
comment on column changement_de_situation.signale_le is 'Instant de réception du message (UTC).';
comment on table decision_sur_changement is 'Décision de l''équipe sur un changement de situation, une seule (critère 5.4) : suspendre les services (la suspension de 5.11 est nommée) ou écarter avec un motif. En ajout seul.';
comment on column decision_sur_changement.changement_id is 'Changement décidé (changement_de_situation.identifiant).';
comment on column decision_sur_changement.etablissement is 'Établissement propriétaire de la donnée.';
comment on column decision_sur_changement.usager_id is 'Usager du changement.';
comment on column decision_sur_changement.issue is 'SUSPENDU ou ECARTE.';
comment on column decision_sur_changement.suspension_id is 'Suspension faite (suspension_de_services.identifiant), pour l''issue SUSPENDU seulement.';
comment on column decision_sur_changement.motif is 'Précision de la suspension, ou motif de l''écart (exigé).';
comment on column decision_sur_changement.par is 'Compte qui a décidé.';
comment on column decision_sur_changement.le is 'Instant de la décision (UTC).';

--changeset telesoin:107-interfaces-hl7-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 19.4 et 5.4 : le journal d'interface et les changements de situation ne se réécrivent pas; la destruction de fin de contrat les efface, celle d'un usager efface ses changements de situation.
-- Différée : le message se consigne dans la même transaction que le changement qu'il produit, après lui. PostgreSQL
-- seulement : H2, base des essais rapides, ne sait pas différer une contrainte.
alter table changement_de_situation add constraint fk_changement_de_situation_message foreign key (message_id)
    references message_d_interface (identifiant) deferrable initially deferred;

create function interfaces_en_ajout_seul() returns trigger language plpgsql as $$
begin
    -- Conditions imbriquées : old.usager_id n'existe que dans les tables qui nomment un usager.
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
        if tg_table_name in ('changement_de_situation', 'decision_sur_changement') then
            if destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
                return old;
            end if;
        end if;
    end if;
    raise exception 'Le journal d''interface et les changements de situation sont en ajout seul (% refusé sur %).',
        tg_op, tg_table_name;
end;
$$;

create trigger message_d_interface_ajout_seul before update or delete on message_d_interface
    for each row execute function interfaces_en_ajout_seul();
create trigger traitement_de_message_ajout_seul before update or delete on traitement_de_message
    for each row execute function interfaces_en_ajout_seul();
create trigger changement_de_situation_ajout_seul before update or delete on changement_de_situation
    for each row execute function interfaces_en_ajout_seul();
create trigger decision_sur_changement_ajout_seul before update or delete on decision_sur_changement
    for each row execute function interfaces_en_ajout_seul();
