--liquibase formatted sql

--changeset telesoin:231-travaux-planifies
--comment Devis 14.8, 17.1 et 13.8 (US-586, ADR-0187) : fenêtres de travaux planifiés par environnement, leur portée, et les avis adressés aux contacts des établissements touchés.
--
-- Une fenêtre est commune à la plateforme : elle ne porte pas d'établissement, seule sa portée en nomme. Elle ne se
-- modifie pas — on l'annule et on en annonce une autre — et ne se retire jamais : l'avis donné court depuis son
-- inscription. Aucune fenêtre n'est insérée ici : la plateforme n'invente aucune annonce.
create table fenetre_de_travaux (
    identifiant          uuid          primary key,
    environnement        varchar(24)   not null,
    debut                timestamp     not null,
    fin                  timestamp     not null,
    toute_la_plateforme  boolean       not null,
    motif                varchar(500)  not null,
    motif_en             varchar(500),
    urgente              boolean       not null,
    exclue_du_calcul     boolean       not null,
    annoncee_par         varchar(128)  not null,
    annoncee_a           timestamp     not null,
    annulee_par          varchar(128),
    annulee_a            timestamp,
    constraint ck_fenetre_de_travaux_environnement check (environnement in ('ESSAI_ET_FORMATION', 'PRODUCTION')),
    constraint ck_fenetre_de_travaux_plage check (fin > debut),
    constraint ck_fenetre_de_travaux_annonce check (debut > annoncee_a),
    constraint ck_fenetre_de_travaux_annulation check ((annulee_par is null) = (annulee_a is null))
);

comment on table fenetre_de_travaux is 'Fenêtre de travaux planifiés (Devis 14.8, 17.1; ADR-0187) : environnement, plage, motif, régime, annonce et annulation; commune à la plateforme.';
comment on column fenetre_de_travaux.identifiant is 'Identifiant de la fenêtre.';
comment on column fenetre_de_travaux.environnement is 'ESSAI_ET_FORMATION (préavis de 20 jours ouvrables) ou PRODUCTION (30).';
comment on column fenetre_de_travaux.debut is 'Début des travaux (UTC).';
comment on column fenetre_de_travaux.fin is 'Fin des travaux (UTC); au plus 12 heures après le début.';
comment on column fenetre_de_travaux.toute_la_plateforme is 'Vrai si les travaux touchent tous les établissements; sinon, ceux de fenetre_de_travaux_portee.';
comment on column fenetre_de_travaux.motif is 'Ce qui sera indisponible, et pourquoi, en français.';
comment on column fenetre_de_travaux.motif_en is 'Le motif en anglais; vide s''il n''est pas rédigé.';
comment on column fenetre_de_travaux.urgente is 'Correctif urgent : le préavis du Devis 14.8 ne s''applique pas.';
comment on column fenetre_de_travaux.exclue_du_calcul is 'Fenêtre exclue du calcul de disponibilité (Devis 17.1) : annoncée 7 jours civils à l''avance, au plus 4 heures par mois et par environnement.';
comment on column fenetre_de_travaux.annoncee_par is 'Compte d''exploitation qui a annoncé la fenêtre.';
comment on column fenetre_de_travaux.annoncee_a is 'Annonce de la fenêtre (UTC), d''où court le préavis.';
comment on column fenetre_de_travaux.annulee_par is 'Compte d''exploitation qui a annulé la fenêtre; vide si elle ne l''est pas.';
comment on column fenetre_de_travaux.annulee_a is 'Annulation de la fenêtre (UTC); vide si elle ne l''est pas.';

create table fenetre_de_travaux_portee (
    fenetre        uuid         not null references fenetre_de_travaux (identifiant),
    etablissement  varchar(32)  not null references etablissement (code),
    constraint pk_fenetre_de_travaux_portee primary key (fenetre, etablissement)
);

comment on table fenetre_de_travaux_portee is 'Établissements nommés par la portée d''une fenêtre de travaux (ADR-0187); aucune ligne si elle touche toute la plateforme.';
comment on column fenetre_de_travaux_portee.fenetre is 'Fenêtre de travaux (fenetre_de_travaux.identifiant).';
comment on column fenetre_de_travaux_portee.etablissement is 'Établissement touché (etablissement.code).';

create table avis_de_travaux (
    fenetre        uuid          not null references fenetre_de_travaux (identifiant),
    nature         varchar(16)   not null,
    rang           integer       not null,
    etablissement  varchar(32)   not null references etablissement (code),
    courriel       varchar(254),
    issue          varchar(16)   not null,
    envoye_a       timestamp     not null,
    constraint pk_avis_de_travaux primary key (fenetre, nature, rang),
    constraint ck_avis_de_travaux_nature check (nature in ('ANNONCE', 'ANNULATION')),
    constraint ck_avis_de_travaux_issue check (issue in ('REMIS', 'NON_REMIS', 'SANS_RELAIS', 'SANS_CONTACT')),
    constraint ck_avis_de_travaux_courriel check ((courriel is null) = (issue = 'SANS_CONTACT'))
);

comment on table avis_de_travaux is 'Avis de travaux adressés aux contacts des établissements touchés (Devis 14.8, ADR-0187), en ajout seul : preuve que l''organisme a été avisé.';
comment on column avis_de_travaux.fenetre is 'Fenêtre de travaux annoncée ou annulée (fenetre_de_travaux.identifiant).';
comment on column avis_de_travaux.nature is 'ANNONCE ou ANNULATION.';
comment on column avis_de_travaux.rang is 'Ordre de l''avis parmi ceux de la même fenêtre et de la même nature, à partir de 1.';
comment on column avis_de_travaux.etablissement is 'Établissement avisé (etablissement.code).';
comment on column avis_de_travaux.courriel is 'Courriel du contact avisé; vide si l''établissement n''a déclaré aucun contact.';
comment on column avis_de_travaux.issue is 'REMIS au relais, NON_REMIS (refusé par le relais), SANS_RELAIS (aucun relais configuré) ou SANS_CONTACT.';
comment on column avis_de_travaux.envoye_a is 'Envoi de l''avis (UTC).';

--changeset telesoin:231-travaux-planifies-postgres dbms:postgresql splitStatements:false
--comment ADR-0187 : portée et avis cloisonnés par établissement (ADR-0090); une fenêtre ne se retire pas et ne change que par son annulation, une seule fois.
select telesoin_cloisonner('fenetre_de_travaux_portee');
select telesoin_cloisonner('avis_de_travaux');

create function fenetre_de_travaux_figee() returns trigger language plpgsql as $$
begin
    if tg_op <> 'UPDATE' then
        raise exception 'Une fenêtre de travaux ne se retire pas : % refusé.', tg_op;
    end if;
    if old.annulee_a is not null
            or (new.identifiant, new.environnement, new.debut, new.fin, new.toute_la_plateforme, new.motif,
                new.motif_en, new.urgente, new.exclue_du_calcul, new.annoncee_par, new.annoncee_a)
               is distinct from
               (old.identifiant, old.environnement, old.debut, old.fin, old.toute_la_plateforme, old.motif,
                old.motif_en, old.urgente, old.exclue_du_calcul, old.annoncee_par, old.annoncee_a) then
        raise exception 'La fenêtre de travaux % ne change que par son annulation, une seule fois.', old.identifiant;
    end if;
    return new;
end;
$$;

comment on function fenetre_de_travaux_figee() is 'Refuse le retrait d''une fenêtre de travaux et toute modification autre que son annulation, une seule fois (ADR-0187).';

create trigger fenetre_de_travaux_figee before update or delete on fenetre_de_travaux
    for each row execute function fenetre_de_travaux_figee();
create trigger fenetre_de_travaux_sans_troncature before truncate on fenetre_de_travaux
    for each statement execute function fenetre_de_travaux_figee();
