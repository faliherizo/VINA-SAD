--liquibase formatted sql

--changeset telesoin:136-notifications-poussees
--comment Critères 6.5 et 6.7 du Devis (ADR-0095) : boîte d'envoi transactionnelle des notifications poussées, journal des livraisons en ajout seul, et appareils mobiles enregistrés.
create table envoi_de_notification (
    identifiant          uuid          primary key,
    etablissement        varchar(32)   not null references etablissement (code),
    destinataire         varchar(128)  not null,
    sujet                varchar(40)   not null,
    canal                varchar(16)   not null,
    cle_d_idempotence    varchar(200)  not null,
    cree_le              timestamp     not null,
    etat                 varchar(16)   not null,
    tentatives           integer       not null,
    prochaine_tentative  timestamp     not null,
    constraint uq_envoi_de_notification_idempotence unique (etablissement, cle_d_idempotence, canal),
    constraint ck_envoi_de_notification_etat check (etat in ('EN_ATTENTE', 'LIVREE', 'ABANDONNEE')),
    constraint ck_envoi_de_notification_tentatives check (tentatives >= 0)
);
create index ix_envoi_de_notification_dus on envoi_de_notification (prochaine_tentative, cree_le);
create index ix_envoi_de_notification_destinataire on envoi_de_notification (etablissement, destinataire, canal, cree_le);

create table livraison_de_notification (
    envoi_id       uuid          not null references envoi_de_notification (identifiant),
    etablissement  varchar(32)   not null references etablissement (code),
    numero         integer       not null,
    le             timestamp     not null,
    issue          varchar(20)   not null,
    detail         varchar(500)  not null,
    primary key (envoi_id, numero),
    constraint ck_livraison_de_notification_issue check (issue in ('LIVREE', 'ECHEC_TEMPORAIRE', 'ECHEC_DEFINITIF'))
);

create table jeton_d_appareil (
    etablissement  varchar(32)   not null references etablissement (code),
    jeton          varchar(260)  not null,
    utilisateur    varchar(128)  not null,
    plateforme     varchar(10)   not null,
    enregistre_le  timestamp     not null,
    primary key (etablissement, jeton),
    constraint ck_jeton_d_appareil_plateforme check (plateforme in ('IOS', 'ANDROID'))
);
create index ix_jeton_d_appareil_utilisateur on jeton_d_appareil (etablissement, utilisateur);

comment on table envoi_de_notification is 'Boîte d''envoi des notifications poussées (critères 6.5 et 6.7, ADR-0095) : déposée dans la transaction du changement, livrée par le relais, reprise à délai croissant. Aucun renseignement de santé : le texte est celui du sujet.';
comment on column envoi_de_notification.identifiant is 'Identifiant de la notification.';
comment on column envoi_de_notification.etablissement is 'Établissement propriétaire de la donnée.';
comment on column envoi_de_notification.destinataire is 'Compte du destinataire.';
comment on column envoi_de_notification.sujet is 'Sujet de la notification (TOURNEE_MODIFIEE, INTERVENTION_A_PLANIFIER), qui en fixe le texte.';
comment on column envoi_de_notification.canal is 'Canal de livraison (APPLICATION, MOBILE).';
comment on column envoi_de_notification.cle_d_idempotence is 'Sujet, origine et destinataire : la même origine déposée deux fois ne part qu''une fois par canal.';
comment on column envoi_de_notification.cree_le is 'Instant du dépôt (UTC).';
comment on column envoi_de_notification.etat is 'EN_ATTENTE, LIVREE ou ABANDONNEE.';
comment on column envoi_de_notification.tentatives is 'Nombre de tentatives de livraison faites.';
comment on column envoi_de_notification.prochaine_tentative is 'Instant (UTC) à partir duquel le relais tente la livraison; après la dernière, l''instant de celle-ci.';
comment on table livraison_de_notification is 'Journal des livraisons de notifications : chaque tentative et son issue (ADR-0095). En ajout seul.';
comment on column livraison_de_notification.envoi_id is 'Notification tentée (envoi_de_notification.identifiant).';
comment on column livraison_de_notification.etablissement is 'Établissement propriétaire de la donnée.';
comment on column livraison_de_notification.numero is 'Rang de la tentative, à partir de 1.';
comment on column livraison_de_notification.le is 'Instant de la tentative (UTC).';
comment on column livraison_de_notification.issue is 'LIVREE, ECHEC_TEMPORAIRE ou ECHEC_DEFINITIF.';
comment on column livraison_de_notification.detail is 'Ce que le canal a répondu (statut, erreur de la passerelle), sans contenu de la notification.';
comment on table jeton_d_appareil is 'Appareils mobiles enregistrés pour recevoir les notifications poussées (ADR-0095); un jeton périmé est retiré.';
comment on column jeton_d_appareil.etablissement is 'Établissement propriétaire de la donnée.';
comment on column jeton_d_appareil.jeton is 'Jeton de la passerelle de notifications (format Expo).';
comment on column jeton_d_appareil.utilisateur is 'Compte qui a enregistré l''appareil.';
comment on column jeton_d_appareil.plateforme is 'IOS ou ANDROID.';
comment on column jeton_d_appareil.enregistre_le is 'Instant du dernier enregistrement (UTC).';

--changeset telesoin:136-notifications-poussees-postgres dbms:postgresql splitStatements:false
--comment Journal des livraisons en ajout seul, et cloisonnement par établissement des trois tables (ADR-0090).
create function livraisons_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Le journal des livraisons est en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

comment on function livraisons_en_ajout_seul() is 'Journal des livraisons de notifications en ajout seul (ADR-0095); seule la destruction de fin de contrat l''efface.';

create trigger livraison_de_notification_ajout_seul before update or delete on livraison_de_notification
    for each row execute function livraisons_en_ajout_seul();

select telesoin_cloisonner('envoi_de_notification');
select telesoin_cloisonner('livraison_de_notification');
select telesoin_cloisonner('jeton_d_appareil');
