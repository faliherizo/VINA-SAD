--liquibase formatted sql

--changeset telesoin:374-activation-du-compte-de-l-usager
--comment US-643 (ADR-0244) : activation de l'invitation au portail — origine, essais faux, compte ouvert, second facteur imposé.
--
-- L'origine distingue l'invitation émise par le personnel (code de remise donné en personne) de celle venue d'une
-- demande de l'usager (US-650) : sans code remis en personne, l'activation impose le second facteur. Cinq essais faux
-- révoquent l'invitation : le compte en est tenu ici, la révocation passant par revoquee_a. Le compte ouvert est relu
-- à la connexion (second facteur imposé à son ouverture), d'où son index.
alter table invitation_au_portail_usager add column origine varchar(24) not null default 'PERSONNEL';
alter table invitation_au_portail_usager add column echecs_d_activation integer not null default 0;
alter table invitation_au_portail_usager add column compte_ouvert varchar(128);
alter table invitation_au_portail_usager add column second_facteur_impose boolean not null default false;
alter table invitation_au_portail_usager add constraint ck_invitation_au_portail_usager_origine
    check (origine in ('PERSONNEL', 'DEMANDE_DE_L_USAGER'));
alter table invitation_au_portail_usager add constraint ck_invitation_au_portail_usager_echecs
    check (echecs_d_activation between 0 and 5);
alter table invitation_au_portail_usager add constraint ck_invitation_au_portail_usager_compte_ouvert
    check ((consommee_a is null and compte_ouvert is null) or (consommee_a is not null and compte_ouvert is not null));
create index ix_invitation_au_portail_usager_compte on invitation_au_portail_usager (compte_ouvert);

comment on column invitation_au_portail_usager.origine is 'PERSONNEL (geste du personnel, code remis en personne) ou DEMANDE_DE_L_USAGER (US-650 : second facteur imposé à l''activation).';
comment on column invitation_au_portail_usager.echecs_d_activation is 'Essais d''activation faux sur l''invitation active; le cinquième la révoque (US-643).';
comment on column invitation_au_portail_usager.compte_ouvert is 'Identifiant de connexion attribué au compte ouvert par l''activation (compte_utilisateur.identifiant); nul tant qu''elle n''est pas consommée.';
comment on column invitation_au_portail_usager.second_facteur_impose is 'Vrai si l''activation a imposé le second facteur au compte ouvert (paramètre secondFacteurDeLUsager ou demande de l''usager); relu à la connexion.';
--rollback drop index ix_invitation_au_portail_usager_compte;
--rollback alter table invitation_au_portail_usager drop constraint ck_invitation_au_portail_usager_compte_ouvert;
--rollback alter table invitation_au_portail_usager drop constraint ck_invitation_au_portail_usager_echecs;
--rollback alter table invitation_au_portail_usager drop constraint ck_invitation_au_portail_usager_origine;
--rollback alter table invitation_au_portail_usager drop column second_facteur_impose;
--rollback alter table invitation_au_portail_usager drop column compte_ouvert;
--rollback alter table invitation_au_portail_usager drop column echecs_d_activation;
--rollback alter table invitation_au_portail_usager drop column origine;
