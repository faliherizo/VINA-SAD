--liquibase formatted sql

--changeset telesoin:110-versement-au-dci
--comment Critère 19.10 du Devis (ADR-0066) : notes d'intervention versées au DCI, chacune réservée une seule fois au message MDM qui la porte au journal d'interface.

create table note_versee_au_dci (
    etablissement  varchar(32)  not null references etablissement (code),
    note_id        uuid         not null,
    message_id     uuid         not null references message_d_interface (identifiant),
    primary key (etablissement, note_id)
);

comment on table note_versee_au_dci is 'Notes d''intervention versées au DCI (critère 19.10, ADR-0066) : une note, un message MDM; la clé primaire le garantit. En ajout seul.';
comment on column note_versee_au_dci.etablissement is 'Établissement propriétaire de la donnée.';
comment on column note_versee_au_dci.note_id is 'Note versée (note_intervention.identifiant).';
comment on column note_versee_au_dci.message_id is 'Message MDM au journal d''interface (message_d_interface.identifiant, direction SORTANT).';

--changeset telesoin:110-versement-au-dci-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 19.10 : une réservation ne se réécrit pas; seule la destruction de fin de contrat l'efface.
create trigger note_versee_au_dci_ajout_seul before update or delete on note_versee_au_dci
    for each row execute function interfaces_en_ajout_seul();
