--liquibase formatted sql

--changeset telesoin:140-registre-des-incidents
--comment Devis 13.8, 14.4 (ADR-0100) : registre des incidents d'exploitation, alimenté par Alertmanager; source de la rubrique « incidents significatifs » du rapport d'exploitation.
--
-- Un signal par changement d'état d'une alerte : déclenchement, puis résolution. La supervision répète ses
-- notifications tant qu'une alerte dure; l'unicité (empreinte, début, état) les reconnaît sans les consigner deux
-- fois. Les incidents se lisent en regroupant les signaux d'une même occurrence (empreinte, début).
--
-- Table de la plateforme, sans colonne etablissement : une alerte vise une instance de l'API, la base ou une sonde,
-- jamais un établissement ni une personne. La sécurité au niveau des lignes (ADR-0090) ne la vise donc pas.
create table signal_d_alerte (
    id         uuid           primary key,
    empreinte  varchar(64)    not null,
    alerte     varchar(128)   not null,
    gravite    varchar(16)    not null,
    etat       varchar(16)    not null,
    resume     varchar(1000)  not null,
    debut_a    timestamp      not null,
    retabli_a  timestamp,
    recu_a     timestamp      not null,
    constraint uk_signal_d_alerte unique (empreinte, debut_a, etat),
    constraint ck_signal_d_alerte_gravite check (gravite in ('P1', 'P2', 'P3', 'P4', 'NON_QUALIFIEE')),
    constraint ck_signal_d_alerte_etat check (etat in ('DECLENCHE', 'RESOLU')),
    constraint ck_signal_d_alerte_retabli check ((etat = 'RESOLU' and retabli_a is not null and retabli_a >= debut_a)
                                                 or (etat = 'DECLENCHE' and retabli_a is null))
);
create index ix_signal_d_alerte_debut on signal_d_alerte (debut_a);

comment on table signal_d_alerte is 'Registre des incidents d''exploitation (ADR-0100) : chaque changement d''état d''une alerte reçue d''Alertmanager, en ajout seul.';
comment on column signal_d_alerte.id is 'Identifiant du signal.';
comment on column signal_d_alerte.empreinte is 'Empreinte de l''alerte calculée par Alertmanager sur ses étiquettes (fingerprint).';
comment on column signal_d_alerte.alerte is 'Nom de la règle d''alerte (alertname).';
comment on column signal_d_alerte.gravite is 'Priorité déclarée par l''étiquette gravite de la règle : P1 à P4, ou NON_QUALIFIEE.';
comment on column signal_d_alerte.etat is 'DECLENCHE ou RESOLU.';
comment on column signal_d_alerte.resume is 'Résumé de la règle (annotation resume), sans renseignement de personne.';
comment on column signal_d_alerte.debut_a is 'Début de l''alerte selon Alertmanager (startsAt), UTC.';
comment on column signal_d_alerte.retabli_a is 'Fin de l''alerte selon Alertmanager (endsAt) pour un signal RESOLU, UTC.';
comment on column signal_d_alerte.recu_a is 'Réception par Télésoin, de son horloge, UTC.';

--changeset telesoin:140-registre-des-incidents-ajout-seul-postgres dbms:postgresql splitStatements:false
create function registre_des_incidents_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Le registre des incidents est en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger signal_d_alerte_ajout_seul before update or delete on signal_d_alerte
    for each row execute function registre_des_incidents_en_ajout_seul();
create trigger signal_d_alerte_sans_troncature before truncate on signal_d_alerte
    for each statement execute function registre_des_incidents_en_ajout_seul();
