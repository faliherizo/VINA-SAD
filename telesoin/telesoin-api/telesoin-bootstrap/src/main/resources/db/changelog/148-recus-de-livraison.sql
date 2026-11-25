--liquibase formatted sql

--changeset telesoin:148-recus-de-livraison
--comment Critère 6.5 du Devis (ADR-0109) : reçus de livraison de la passerelle mobile à relire, et leurs issues ajoutées au journal des livraisons.
create table recu_a_relire (
    etablissement  varchar(32)   not null references etablissement (code),
    ticket         varchar(100)  not null,
    envoi_id       uuid          not null references envoi_de_notification (identifiant),
    jeton          varchar(260)  not null,
    accepte_le     timestamp     not null,
    relu_le        timestamp,
    primary key (etablissement, ticket)
);
create index ix_recu_a_relire_en_attente on recu_a_relire (relu_le, accepte_le);

alter table livraison_de_notification drop constraint ck_livraison_de_notification_issue;
alter table livraison_de_notification add constraint ck_livraison_de_notification_issue check (issue in
    ('LIVREE', 'ECHEC_TEMPORAIRE', 'ECHEC_DEFINITIF', 'RECU_REMIS', 'RECU_REFUSE', 'RECU_APPAREIL_PERIME',
     'RECU_INDISPONIBLE'));

comment on table recu_a_relire is 'Reçus de livraison que la passerelle mobile laisse à relire, un par appareil accepté (critère 6.5, ADR-0109) : relus un quart d''heure après l''acceptation, consignés au journal des livraisons.';
comment on column recu_a_relire.etablissement is 'Établissement propriétaire de la donnée.';
comment on column recu_a_relire.ticket is 'Ticket rendu par la passerelle à l''acceptation, qui désigne le reçu.';
comment on column recu_a_relire.envoi_id is 'Notification acceptée (envoi_de_notification.identifiant).';
comment on column recu_a_relire.jeton is 'Jeton de l''appareil visé, retiré si le reçu le dit inconnu.';
comment on column recu_a_relire.accepte_le is 'Instant (UTC) de l''acceptation par la passerelle.';
comment on column recu_a_relire.relu_le is 'Instant (UTC) où le reçu a été relu et consigné; vide tant qu''il reste à relire.';
comment on column livraison_de_notification.issue is 'LIVREE, ECHEC_TEMPORAIRE ou ECHEC_DEFINITIF pour une tentative; RECU_REMIS, RECU_REFUSE, RECU_APPAREIL_PERIME ou RECU_INDISPONIBLE pour la relecture d''un reçu de la passerelle (ADR-0109).';

--changeset telesoin:148-recus-de-livraison-postgres dbms:postgresql
--comment Cloisonnement par établissement des reçus à relire (ADR-0090).
select telesoin_cloisonner('recu_a_relire');
