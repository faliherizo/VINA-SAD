--liquibase formatted sql

--changeset telesoin:243-presence-partagee-entre-les-instances
--comment Critère 17.5 du Devis (ADR-0191) : la présence des personnes connectées au temps réel est partagée entre les instances de l'API, comme les sessions HTTP et les diffusions (ADR-0049, ADR-0131).
--
-- Table technique, sans colonne d'établissement, que toutes les instances lisent et écrivent : une ligne par
-- connexion temps réel ouverte. Une instance renouvelle ses lignes à intervalle régulier; celles d'une instance
-- arrêtée sans prévenir cessent d'être renouvelées, ne comptent plus passé leur validité, puis sont effacées. Les
-- instants sont ceux de la base, seule horloge commune à toutes les instances.
create table presence_temps_reel (
    instance      varchar(64)              not null,
    session_stomp varchar(128)             not null,
    utilisateur   varchar(320)             not null,
    renouvelee_a  timestamp with time zone not null default now(),
    constraint pk_presence_temps_reel primary key (instance, session_stomp)
);
create index ix_presence_temps_reel_utilisateur on presence_temps_reel (utilisateur);
create index ix_presence_temps_reel_renouvelee on presence_temps_reel (renouvelee_a);

comment on table presence_temps_reel is 'Connexions temps réel ouvertes, partagées entre les instances de l''API pour dire qui est joignable (Devis 17.5, ADR-0191). Éphémère : une ligne disparaît à la déconnexion, ou passé sa validité si son instance s''est arrêtée.';
comment on column presence_temps_reel.instance is 'Identifiant de l''instance de l''API qui tient la connexion, tiré à son démarrage.';
comment on column presence_temps_reel.session_stomp is 'Identifiant de la session STOMP chez cette instance.';
comment on column presence_temps_reel.utilisateur is 'Identifiant de connexion de la personne connectée.';
comment on column presence_temps_reel.renouvelee_a is 'Dernier renouvellement par l''instance, à l''horloge de la base; au-delà de la validité, la connexion ne compte plus.';
--rollback drop table presence_temps_reel;
