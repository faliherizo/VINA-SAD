--liquibase formatted sql

--changeset telesoin:103-invitations-au-portail-partenaire
--comment Critère 8.6 du Devis (ADR-0059) : invitations par courriel à ouvrir le portail partenaire quand un avis nouveau l'y attend, et les avis qu'elles signalaient, pour qu'un même avis n'en déclenche jamais deux.
--
-- L'invitation ne porte rien de clinique : son texte est fixe (InvitationAuPortail.MESSAGE). Seuls le courriel de
-- la fiche du partenaire et les clés des avis (nature, référence, instant) sont gardés.

create table invitation_au_portail (
    identifiant   uuid          primary key,
    etablissement varchar(32)   not null references etablissement (code),
    partenaire_id uuid          not null,
    destinataire  varchar(254)  not null,
    emise_le      timestamp     not null,
    remise        boolean       not null
);
create index ix_invitation_au_portail_partenaire on invitation_au_portail (etablissement, partenaire_id);

create table invitation_au_portail_avis (
    invitation_id uuid          not null references invitation_au_portail (identifiant),
    etablissement varchar(32)   not null,
    nature        varchar(40)   not null,
    reference     uuid          not null,
    le            timestamp     not null,
    primary key (invitation_id, nature, reference, le)
);

comment on table invitation_au_portail is 'Invitation par courriel à ouvrir le portail partenaire (critère 8.6, ADR-0059), remise ou non; texte fixe, sans contenu clinique.';
comment on column invitation_au_portail.identifiant is 'Identifiant de l''invitation.';
comment on column invitation_au_portail.etablissement is 'Établissement dont le portail invite.';
comment on column invitation_au_portail.partenaire_id is 'Partenaire invité.';
comment on column invitation_au_portail.destinataire is 'Courriel de la fiche du partenaire au moment de l''envoi.';
comment on column invitation_au_portail.emise_le is 'Instant de l''envoi (UTC).';
comment on column invitation_au_portail.remise is 'Vrai si le relais de courriel a accepté l''envoi; une invitation non remise laisse ses avis à signaler.';
comment on table invitation_au_portail_avis is 'Avis du portail qu''une invitation signalait (critère 8.6, ADR-0059).';
comment on column invitation_au_portail_avis.invitation_id is 'Invitation qui signalait l''avis.';
comment on column invitation_au_portail_avis.etablissement is 'Établissement de l''invitation.';
comment on column invitation_au_portail_avis.nature is 'Nature de l''avis (NatureDAvis : NOUVELLE_DEMANDE, MESSAGE_RECU, ECHEANCE_DE_LA_DEMANDE…).';
comment on column invitation_au_portail_avis.reference is 'Ce que l''avis désigne : orientation, mandat ou entente.';
comment on column invitation_au_portail_avis.le is 'Instant du fait ou de l''échéance que l''avis porte (UTC).';

--changeset telesoin:103-invitations-en-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 8.6 : les invitations et leurs avis sont en ajout seul; seule la destruction de fin de contrat (FONC-S07) les efface.
create function invitations_au_portail_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les invitations au portail partenaire sont en ajout seul (% refusé sur %).', tg_op, tg_table_name;
end;
$$;

create trigger invitation_au_portail_ajout_seul before update or delete on invitation_au_portail
    for each row execute function invitations_au_portail_en_ajout_seul();
create trigger invitation_au_portail_sans_troncature before truncate on invitation_au_portail
    for each statement execute function invitations_au_portail_en_ajout_seul();
create trigger invitation_au_portail_avis_ajout_seul before update or delete on invitation_au_portail_avis
    for each row execute function invitations_au_portail_en_ajout_seul();
create trigger invitation_au_portail_avis_sans_troncature before truncate on invitation_au_portail_avis
    for each statement execute function invitations_au_portail_en_ajout_seul();
