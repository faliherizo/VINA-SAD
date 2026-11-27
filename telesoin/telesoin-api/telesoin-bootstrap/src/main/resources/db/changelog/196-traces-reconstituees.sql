--liquibase formatted sql

--changeset telesoin:196-traces-reconstituees
--comment Critère 6.3 (ADR-0144) : les plans de routes antérieurs au tracé (ADR-0104, Liquibase 144) reçoivent après coup le tracé de leurs routes, par une reprise idempotente, par lots bornés et journalisée. Le retour de route est en ajout seul : le tracé reconstitué s'ajoute à côté, la version planifiée ne change pas.
--
-- Une ligne par route reprise, quelle qu'en soit l'issue : une route consignée ne se reprend plus, et un passage
-- interrompu reprend où il s'est arrêté. Seules des coordonnées y figurent : ni nom ni adresse.
create table trace_reconstituee (
    version_id     uuid          not null references version_de_plan_de_routes (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    intervenant    varchar(128)  not null,
    issue          varchar(16)   not null,
    trace          text,
    passages       text,
    reconstitue_le timestamp     not null,
    primary key (version_id, intervenant),
    constraint ck_trace_reconstituee_issue check (issue in ('RECONSTITUE', 'SANS_CHEMIN', 'LIEUX_INCONNUS')),
    constraint ck_trace_reconstituee_trace check ((issue = 'RECONSTITUE' and trace is not null and passages is not null)
        or (issue <> 'RECONSTITUE' and trace is null and passages is null))
);

create table reprise_des_traces (
    identifiant    uuid          primary key,
    etablissement  varchar(32)   not null references etablissement (code),
    declencheur    varchar(16)   not null,
    par            varchar(128)  not null,
    debut          timestamp     not null,
    fin            timestamp     not null,
    statut         varchar(20)   not null,
    reconstituees  integer       not null,
    sans_chemin    integer       not null,
    lieux_inconnus integer       not null,
    constraint ck_reprise_des_traces_declencheur check (declencheur in ('EXPLOITATION', 'ORDONNANCEUR')),
    constraint ck_reprise_des_traces_statut check (statut in ('MOTEUR_ABSENT', 'MOTEUR_EN_DEFAUT', 'A_POURSUIVRE',
        'TERMINEE')),
    constraint ck_reprise_des_traces_comptes check (reconstituees >= 0 and sans_chemin >= 0 and lieux_inconnus >= 0),
    constraint ck_reprise_des_traces_instants check (fin >= debut)
);
create index ix_reprise_des_traces_etablissement on reprise_des_traces (etablissement, debut);

comment on table trace_reconstituee is 'Tracé reconstitué après coup d''une route d''un plan antérieur au tracé (critère 6.3, ADR-0144), ou raison pour laquelle il n''a pu l''être; une ligne par route, en ajout seul. La version du plan reste telle qu''elle a été planifiée.';
comment on column trace_reconstituee.version_id is 'Version du plan (version_de_plan_de_routes.identifiant).';
comment on column trace_reconstituee.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column trace_reconstituee.intervenant is 'Intervenant de la route (retour_de_route.intervenant).';
comment on column trace_reconstituee.issue is 'RECONSTITUE (tracé calculé), SANS_CHEMIN (le réseau ne relie pas les points) ou LIEUX_INCONNUS (un point de passage non localisé).';
comment on column trace_reconstituee.trace is 'Géométrie de la route sur le réseau routier, polyligne encodée de précision 5; NULL sans tracé.';
comment on column trace_reconstituee.passages is 'Points de passage reliés par le tracé — départ, visites dans l''ordre planifié, retour —, polyligne encodée de précision 5; NULL sans tracé.';
comment on column trace_reconstituee.reconstitue_le is 'Instant de la reprise de cette route (UTC).';
comment on table reprise_des_traces is 'Journal des passages de la reprise des tracés (critère 6.3, ADR-0144), un par établissement et par passage, en ajout seul.';
comment on column reprise_des_traces.identifiant is 'Identifiant du passage.';
comment on column reprise_des_traces.etablissement is 'Établissement repris (etablissement.code).';
comment on column reprise_des_traces.declencheur is 'EXPLOITATION (une personne qui détient planification.traces.reconstituer) ou ORDONNANCEUR.';
comment on column reprise_des_traces.par is 'Compte qui a lancé le passage, ou « ordonnanceur ».';
comment on column reprise_des_traces.debut is 'Début du passage (UTC).';
comment on column reprise_des_traces.fin is 'Fin du passage (UTC).';
comment on column reprise_des_traces.statut is 'MOTEUR_ABSENT (aucun service d''itinéraires : rien de fait), MOTEUR_EN_DEFAUT (arrêté, reprendra), A_POURSUIVRE (lot plein) ou TERMINEE.';
comment on column reprise_des_traces.reconstituees is 'Routes dont le tracé a été reconstitué.';
comment on column reprise_des_traces.sans_chemin is 'Routes que le réseau routier ne relie pas.';
comment on column reprise_des_traces.lieux_inconnus is 'Routes dont un point de passage n''est pas localisé.';

--changeset telesoin:196-traces-reconstituees-postgres dbms:postgresql
--comment Critère 6.3 : tracés reconstitués et journal de la reprise en ajout seul, comme les plans de routes (seule la destruction de fin de contrat les efface), cloisonnés par établissement (ADR-0090).
create trigger trace_reconstituee_ajout_seul before update or delete on trace_reconstituee
    for each row execute function routes_en_ajout_seul();
create trigger trace_reconstituee_sans_troncature before truncate on trace_reconstituee
    for each statement execute function routes_en_ajout_seul();
create trigger reprise_des_traces_ajout_seul before update or delete on reprise_des_traces
    for each row execute function routes_en_ajout_seul();
create trigger reprise_des_traces_sans_troncature before truncate on reprise_des_traces
    for each statement execute function routes_en_ajout_seul();
select telesoin_cloisonner('trace_reconstituee');
select telesoin_cloisonner('reprise_des_traces');
