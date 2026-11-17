--liquibase formatted sql

--changeset telesoin:041-journal-chaine-d-empreintes
--comment FONC-S02 (ADR-0013) : journal scellé par chaînage d'empreintes, par établissement.
--
-- Chaque entrée porte son rang dans la chaîne de son établissement, l'empreinte de la précédente
-- et la sienne (SHA-256 d'une forme canonique de tous ses champs). Modifier, retirer ou intercaler
-- une entrée rompt la chaîne à cet endroit; la vérification le signale.
--
-- POINT DE DÉPART DE LA CHAÎNE : cette migration. Les entrées déjà présentes gardent un rang et des
-- empreintes nuls : elles restent consultables et exportables, mais rien ne permet d'établir après
-- coup qu'elles n'ont pas été modifiées avant aujourd'hui — les sceller maintenant attesterait
-- seulement de leur état du jour, sous une apparence de preuve plus ancienne qu'elle. La
-- vérification d'intégrité les compte à part (« antérieures au scellement »). La première entrée
-- consignée après la migration prend le rang 1, à la suite de l'empreinte d'origine (64 zéros).
--
-- « provenance » : établissement depuis lequel l'acte a été posé lorsqu'il diffère de celui dont
-- l'entrée relève — l'exploitation de la plateforme agissant sur un établissement (DYN-SA-09).

alter table journal_utilisation add column rang bigint;
alter table journal_utilisation add column empreinte_precedente varchar(128);
alter table journal_utilisation add column empreinte varchar(128);
alter table journal_utilisation add column provenance varchar(32);

-- Un rang n'est attribué qu'une fois par établissement; les entrées antérieures (rang nul) n'entrent
-- pas dans la contrainte. L'index sert aussi la relecture de la chaîne par rang croissant.
create unique index uq_journal_rang on journal_utilisation (etablissement, rang);

-- Tête de chaîne : verrou du scellement, et témoin d'une fin de journal tronquée.
create table journal_tete_de_chaine (
    etablissement varchar(32)  primary key,
    rang          bigint       not null,
    empreinte     varchar(128) not null
);

--changeset telesoin:041-journal-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment FONC-S02 (ADR-0013) : le journal refuse toute modification et toute suppression.
--
-- La détection par empreintes dit qu'une entrée a été altérée; ce déclencheur empêche de le faire
-- par l'application, ou par une requête de maintenance distraite. Il ne prétend pas arrêter qui
-- détient les droits du propriétaire de la base : celui-là peut le désactiver — et c'est alors la
-- chaîne d'empreintes qui le trahit. Une future purge au-delà de la durée de conservation (ADR-0013,
-- « audit.retention ») passera par une procédure explicite et tracée, non par la levée de ce verrou.
create function journal_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Le journal d''utilisation est en ajout seul : % refusé.', tg_op;
end;
$$;

create trigger journal_sans_modification
    before update or delete on journal_utilisation
    for each row execute function journal_en_ajout_seul();

create trigger journal_sans_troncature
    before truncate on journal_utilisation
    for each statement execute function journal_en_ajout_seul();
