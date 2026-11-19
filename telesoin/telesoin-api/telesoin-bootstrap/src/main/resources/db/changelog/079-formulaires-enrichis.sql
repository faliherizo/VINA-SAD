--liquibase formatted sql

--changeset telesoin:079-formulaires-enrichis
--comment Lot A3 (critères 1.2, 4.3, 4.4, 4.5, 4.9 et 4.10 du Devis, ADR-0032) : définition enrichie des formulaires, retraits datés de versions, saisies progressives.
--
-- La définition enrichie d'une version — sections, propriétés de chaque champ (section, condition et
-- calcul déclaratifs, source de préremplissage), validations croisées, règle d'applicabilité — est
-- un document que seul le code écrit, depuis des types du domaine : elle se garde en JSON dans une
-- colonne de la version et du brouillon, comme les modèles de paramétrage (043). Une version publiée
-- avant le lot n'en a pas (NULL) et se relit à l'identique : rien d'existant n'est réécrit.
--
-- Le retrait d'une version et la saisie progressive sont des tables propres, chacune portant
-- l'établissement : l'export complet les emporte et la destruction de fin de contrat les efface sans
-- classement particulier (PerimetreDeLExport, PerimetreDeLaDestruction); la saisie porte aussi
-- l'usager, et la destruction ciblée d'un usager l'efface. Comme pour les demandes (076), aucune clé
-- étrangère vers usager ni vers questionnaire_version, aucune clé composite.

alter table questionnaire_version add column enrichissement text;
alter table questionnaire_brouillon add column enrichissement text;

comment on column questionnaire_version.enrichissement is 'Définition enrichie de la version (lot A3, ADR-0032), en JSON écrit par le code : sections, propriétés des champs (section, afficherSi, calcul, source), validations croisées, applicabilité; NULL pour une version du moteur d''origine.';
comment on column questionnaire_brouillon.enrichissement is 'Définition enrichie du brouillon (lot A3, ADR-0032), même JSON que questionnaire_version.enrichissement; NULL si le brouillon n''en a pas.';

-- Retrait daté d'une version publiée (critère 4.10) : la version ne s'offre plus à une nouvelle saisie
-- à partir de effectif_a; elle reste lisible, et les fiches qu'elle a recueillies avec elle. Une
-- version se retire une fois, en ajout seul.
create table questionnaire_retrait (
    identifiant        uuid         primary key,
    etablissement      varchar(32)  not null references etablissement (code),
    code_questionnaire varchar(64)  not null,
    numero_version     integer      not null,
    effectif_a         timestamp    not null,
    consigne_a         timestamp    not null,
    auteur             varchar(128) not null,
    motif              varchar(500) not null,
    constraint uq_questionnaire_retrait unique (etablissement, code_questionnaire, numero_version),
    constraint ck_questionnaire_retrait_numero check (numero_version >= 1)
);

-- Saisie progressive d'un formulaire de l'intervenant (critères 4.4 et 4.5) : un brouillon enregistré
-- au fil de la saisie, puis finalisé en fiche (reponse_questionnaire) ou abandonné. Les réponses et
-- leurs provenances sont des documents JSON écrits par le code; seule la fiche finalisée entre au
-- dossier.
create table formulaire_saisie (
    identifiant           uuid         primary key,
    etablissement         varchar(32)  not null references etablissement (code),
    usager_id             uuid         not null,
    code_formulaire       varchar(64)  not null,
    numero_version        integer      not null,
    auteur                varchar(128) not null,
    contexte_intervention varchar(64),
    ouverte_a             timestamp    not null,
    modifiee_a            timestamp    not null,
    statut                varchar(16)  not null,
    reponses              text         not null,
    origines              text         not null,
    fiche_id              uuid,
    close_a               timestamp,
    constraint ck_formulaire_saisie_statut check (statut in ('EN_COURS', 'FINALISEE', 'ABANDONNEE')),
    constraint ck_formulaire_saisie_cloture check (
        (statut = 'EN_COURS' and close_a is null and fiche_id is null)
        or (statut = 'FINALISEE' and close_a is not null and fiche_id is not null)
        or (statut = 'ABANDONNEE' and close_a is not null and fiche_id is null)),
    constraint ck_formulaire_saisie_dates check (modifiee_a >= ouverte_a)
);
-- La reprise lit les saisies d'un usager, les plus récentes d'abord.
create index ix_formulaire_saisie_usager on formulaire_saisie (etablissement, usager_id, modifiee_a);

comment on table questionnaire_retrait is 'Retrait daté d''une version publiée de formulaire (critère 4.10 du Devis, ADR-0032); en ajout seul, une fois par version.';
comment on column questionnaire_retrait.identifiant is 'Identifiant du retrait.';
comment on column questionnaire_retrait.etablissement is 'Établissement qui retire la version (etablissement.code).';
comment on column questionnaire_retrait.code_questionnaire is 'Code du formulaire (questionnaire_version.code).';
comment on column questionnaire_retrait.numero_version is 'Numéro de la version retirée (questionnaire_version.numero_version).';
comment on column questionnaire_retrait.effectif_a is 'Instant à partir duquel la version ne s''offre plus à une nouvelle saisie (UTC); jamais antérieur à la décision.';
comment on column questionnaire_retrait.consigne_a is 'Instant où le retrait a été décidé (UTC).';
comment on column questionnaire_retrait.auteur is 'Compte qui a retiré la version.';
comment on column questionnaire_retrait.motif is 'Pourquoi la version cesse d''être offerte.';

comment on table formulaire_saisie is 'Saisie progressive d''un formulaire de l''intervenant (critères 4.4 et 4.5 du Devis, ADR-0032) : brouillon, puis fiche ou abandon; figée une fois close.';
comment on column formulaire_saisie.identifiant is 'Identifiant de la saisie.';
comment on column formulaire_saisie.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column formulaire_saisie.usager_id is 'Usager au sujet duquel le formulaire est rempli (usager.identifiant).';
comment on column formulaire_saisie.code_formulaire is 'Code du formulaire (questionnaire_version.code).';
comment on column formulaire_saisie.numero_version is 'Version ouverte et remplie (questionnaire_version.numero_version); la saisie y reste attachée.';
comment on column formulaire_saisie.auteur is 'Compte qui a ouvert la saisie, seul à pouvoir la reprendre.';
comment on column formulaire_saisie.contexte_intervention is 'Contexte d''intervention déclaré à l''ouverture (valeur_referentiel.code, type contexte-d-intervention); NULL si aucun.';
comment on column formulaire_saisie.ouverte_a is 'Instant d''ouverture (UTC).';
comment on column formulaire_saisie.modifiee_a is 'Instant du dernier enregistrement (UTC).';
comment on column formulaire_saisie.statut is 'EN_COURS, puis FINALISEE ou ABANDONNEE, une fois.';
comment on column formulaire_saisie.reponses is 'Réponses enregistrées, en JSON écrit par le code (clé de question, ou CODE[n] dans un groupe répétable).';
comment on column formulaire_saisie.origines is 'Provenance des réponses préremplies encore inchangées, en JSON écrit par le code : source, libellé, valeur lue, date de la donnée.';
comment on column formulaire_saisie.fiche_id is 'Fiche produite par la finalisation (reponse_questionnaire.id); NULL sinon.';
comment on column formulaire_saisie.close_a is 'Instant de la finalisation ou de l''abandon (UTC); NULL tant que la saisie est en cours.';

--changeset telesoin:079-formulaires-enrichis-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critère 4.10 : les retraits de versions en ajout seul; critère 4.5 : une saisie close (finalisée ou abandonnée) ne se modifie plus; imposé par la base, seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
create function retraits_de_versions_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' and destruction_de_fin_de_contrat_en_cours(old.etablissement) then
        return old;
    end if;
    raise exception 'Les retraits de versions sont en ajout seul, chaque ligne immuable : % refusé.', tg_op;
end;
$$;

create trigger questionnaire_retrait_ajout_seul before update or delete on questionnaire_retrait
    for each row execute function retraits_de_versions_en_ajout_seul();
create trigger questionnaire_retrait_sans_troncature before truncate on questionnaire_retrait
    for each statement execute function retraits_de_versions_en_ajout_seul();

create function saisie_close_sans_reecriture() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.statut = 'EN_COURS'
           and (new.identifiant, new.etablissement, new.usager_id, new.code_formulaire, new.numero_version,
                new.auteur, new.contexte_intervention, new.ouverte_a)
               is not distinct from
               (old.identifiant, old.etablissement, old.usager_id, old.code_formulaire, old.numero_version,
                old.auteur, old.contexte_intervention, old.ouverte_a) then
            return new;
        end if;
    end if;
    raise exception 'Une saisie de formulaire ne se supprime pas, et ne se modifie plus une fois close : % refusé.', tg_op;
end;
$$;

create trigger formulaire_saisie_close_figee before update or delete on formulaire_saisie
    for each row execute function saisie_close_sans_reecriture();
create trigger formulaire_saisie_sans_troncature before truncate on formulaire_saisie
    for each statement execute function saisie_close_sans_reecriture();

comment on function retraits_de_versions_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des retraits de versions de formulaires (critère 4.10), sauf la suppression par une destruction de fin de contrat en cours (FONC-S07).';
comment on function saisie_close_sans_reecriture() is 'N''admet sur une saisie de formulaire que les mises à jour d''une saisie en cours, sans changer ce qui l''identifie (critère 4.5); la suppression seulement par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
