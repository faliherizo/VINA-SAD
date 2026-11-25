--liquibase formatted sql

--changeset telesoin:158-anomalies-relevees
--comment Critère 6.7 du Devis (ADR-0117) : anomalies de planification relevées par la veille, pour annoncer de nouveau celle qui revient à l'identique.
create table anomalie_relevee (
    etablissement    varchar(32)   not null references etablissement (code),
    equipe_id        uuid          not null references equipe (identifiant),
    empreinte        varchar(64)   not null,
    rang             integer       not null check (rang >= 1),
    resolue_le       timestamp,
    en_cours         boolean       not null,
    intervention_le  timestamp     not null,
    primary key (etablissement, equipe_id, empreinte),
    constraint ck_anomalie_relevee_resolue check (en_cours or resolue_le is not null)
);

comment on table anomalie_relevee is 'Anomalies de planification que la veille a relevées et dont l''intervention est à venir (critère 6.7, ADR-0117). Aucun renseignement de santé; une ligne s''efface dès que son intervention a commencé.';
comment on column anomalie_relevee.etablissement is 'Établissement propriétaire de la donnée.';
comment on column anomalie_relevee.equipe_id is 'Équipe dont l''agenda porte l''anomalie (equipe.identifiant).';
comment on column anomalie_relevee.empreinte is 'Empreinte de l''anomalie : la même d''un passage à l''autre.';
comment on column anomalie_relevee.rang is 'Rang de son apparition : 1, puis un de plus chaque fois qu''elle revient après avoir été résolue.';
comment on column anomalie_relevee.resolue_le is 'Instant (UTC) où la veille a cessé de la relever, la dernière fois.';
comment on column anomalie_relevee.en_cours is 'Vrai tant que chaque passage de la veille la relève.';
comment on column anomalie_relevee.intervention_le is 'Début (UTC) de l''intervention en cause.';

--changeset telesoin:158-anomalies-relevees-postgres dbms:postgresql
--comment Cloisonnement par établissement des anomalies relevées (ADR-0090).
select telesoin_cloisonner('anomalie_relevee');
