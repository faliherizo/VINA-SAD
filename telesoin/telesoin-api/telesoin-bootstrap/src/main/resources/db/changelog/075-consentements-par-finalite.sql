--liquibase formatted sql

--changeset telesoin:075-consentements-par-finalite
--comment Devis 16.18 (ADR-0028) : consentement de l'usager par finalité, avec sa preuve, sa révocation datée et son historique, en ajout seul.
--
-- Les finalités (communications, portail, recherche, objets connectés, partenaires) et les moyens de
-- recueil sont des référentiels (valeur_referentiel, 037), semés à la première lecture : aucune valeur
-- n'est insérée ici. Aucun consentement n'est reconstitué non plus : la plateforme n'en a jamais
-- consigné par finalité, et un accord inventé serait pire qu'un accord absent. Chaque finalité dit
-- elle-même, par son attribut consentementExige, ce que vaut l'absence de déclaration.
--
-- Une ligne par déclaration — accord, refus ou révocation —, jamais modifiée ni retirée : l'état se lit
-- sur la ligne de plus haut rang pour l'usager et la finalité. L'unicité du rang refuse deux
-- déclarations concurrentes qui prétendraient suivre la même. La version du texte présenté est exigée
-- de l'accord et du refus, sur lesquels l'usager s'est prononcé; une révocation s'en passe.
--
-- L'établissement est porté par chaque ligne, avec l'usager : l'export complet l'emporte et les deux
-- destructions l'effacent sans classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction).
-- Pas de clé étrangère vers usager, comme rattachement_usager (071) : la destruction ciblée efface
-- par la colonne usager_id. Les clés vers valeur_referentiel, d'une colonne, sont gardées.
create table consentement_finalite (
    identifiant        uuid          primary key,
    etablissement      varchar(32)   not null references etablissement (code),
    usager_id          uuid          not null,
    finalite_valeur_id uuid          not null references valeur_referentiel (id),
    rang               integer       not null,
    nature             varchar(16)   not null,
    survenue_a         timestamp     not null,
    recueilli_par      varchar(128)  not null,
    moyen_valeur_id    uuid          not null references valeur_referentiel (id),
    version_du_texte   varchar(64),
    motif              varchar(512),
    constraint uq_consentement_finalite_rang unique (etablissement, usager_id, finalite_valeur_id, rang),
    constraint ck_consentement_finalite_rang check (rang >= 1),
    constraint ck_consentement_finalite_nature check (nature in ('ACCORD', 'REFUS', 'REVOCATION')),
    constraint ck_consentement_finalite_version check (nature = 'REVOCATION' or version_du_texte is not null)
);
create index ix_consentement_finalite_usager on consentement_finalite (etablissement, usager_id);

comment on table consentement_finalite is 'Consentement de l''usager par finalité (Devis 16.18) : accords, refus et révocations, avec leur preuve; en ajout seul, chaque ligne immuable.';
comment on column consentement_finalite.identifiant is 'Identifiant de la déclaration.';
comment on column consentement_finalite.etablissement is 'Établissement de l''usager (etablissement.code).';
comment on column consentement_finalite.usager_id is 'Usager qui s''est prononcé (usager.identifiant).';
comment on column consentement_finalite.finalite_valeur_id is 'Finalité visée (valeur_referentiel.id, type finalite-de-consentement).';
comment on column consentement_finalite.rang is 'Rang de la déclaration dans l''historique de l''usager pour cette finalité, à partir de 1; la plus haute donne l''état.';
comment on column consentement_finalite.nature is 'ACCORD, REFUS (opposition sans accord préalable) ou REVOCATION (retrait d''un accord en vigueur).';
comment on column consentement_finalite.survenue_a is 'Instant de la déclaration (UTC); la révocation est datée par lui.';
comment on column consentement_finalite.recueilli_par is 'Compte de la personne qui a recueilli et consigné la déclaration.';
comment on column consentement_finalite.moyen_valeur_id is 'Moyen de recueil (valeur_referentiel.id, type moyen-de-recueil-du-consentement).';
comment on column consentement_finalite.version_du_texte is 'Référence de la version du texte d''information présenté à l''usager; obligatoire pour un accord ou un refus.';
comment on column consentement_finalite.motif is 'Motif donné par l''usager, s''il en a donné un; NULL sinon.';

--changeset telesoin:075-consentements-par-finalite-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Devis 16.18 : l'historique des consentements par finalité est en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) l'effacent.
--
-- Mêmes deux exceptions que l'historique clinique (062) et l'historique des tâches (067), aux mêmes
-- conditions vérifiées par la base : la destruction de fin de contrat de l'établissement de la ligne,
-- et la destruction des renseignements de l'usager de la ligne sur instruction. Le paramètre seul
-- n'ouvre rien. Sous H2 (profil de développement), l'ajout seul n'est tenu que par le dépôt, qui
-- n'offre ni modification ni suppression.
create function consentements_par_finalite_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'L''historique des consentements par finalité est en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger consentement_finalite_ajout_seul before update or delete on consentement_finalite
    for each row execute function consentements_par_finalite_en_ajout_seul();
create trigger consentement_finalite_sans_troncature before truncate on consentement_finalite
    for each statement execute function consentements_par_finalite_en_ajout_seul();

comment on function consentements_par_finalite_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature de l''historique des consentements par finalité (Devis 16.18), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
