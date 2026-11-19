--liquibase formatted sql

--changeset telesoin:077-plans-d-intervention
--comment Lot D1 (critères 4.2 et 4.11 du Devis, ADR-0030) : plans d'intervention SAD (PTI, plans de soins, PI, PII, PSI) et leurs versions, en ajout seul.
--
-- Un plan est un en-tête immuable (type, titre, usager) et une suite de versions complètes : réviser un
-- plan, c'est ajouter une version, jamais en réécrire une (ADR-0018, comme 062, 067 et 073). Chaque version
-- porte tous ses éléments et leurs responsables, pour que la version en vigueur à une date se lise sans
-- rejouer l'historique, et que deux versions quelconques se comparent directement (critère 4.11).
--
-- Rien d'existant n'est réécrit et aucune donnée n'est inventée : aucun plan n'est reconstitué. Les types
-- de plan sont des valeurs de référentiel (valeur_referentiel, 037, type « type-de-plan »), semées à la
-- première lecture (ConfigurationReferentiels).
--
-- Chaque table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de
-- contrat et la destruction ciblée d'un usager l'effacent sans classement particulier (PerimetreDeLExport,
-- PerimetreDeLaDestruction). Comme pour fiche_usager (073), aucune clé étrangère vers usager ni vers le
-- problème de santé visé, et aucune clé composite : l'ordre de la destruction ne suit que les clés d'une
-- colonne. La demande de services d'où découle un plan (lot C) n'est qu'un identifiant opaque, sans clé.
create table plan_intervention (
    identifiant        uuid         primary key,
    etablissement      varchar(32)  not null references etablissement (code),
    usager_id          uuid         not null,
    type_valeur_id     uuid         not null references valeur_referentiel (id),
    titre              varchar(200) not null,
    demande_service_id uuid
);
create index ix_plan_intervention_usager on plan_intervention (etablissement, usager_id);

-- Le numéro est unique par plan : deux révisions concurrentes ne prennent pas le même rang. Le motif est
-- exigé à partir de la deuxième version : une révision dit pourquoi le plan change.
create table plan_intervention_version (
    identifiant   uuid         primary key,
    plan_id       uuid         not null references plan_intervention (identifiant),
    etablissement varchar(32)  not null references etablissement (code),
    usager_id     uuid         not null,
    numero        integer      not null,
    en_vigueur_le date         not null,
    auteur        varchar(128) not null,
    enregistree_a timestamp    not null,
    motif         varchar(500),
    constraint uq_plan_intervention_version unique (plan_id, numero),
    constraint ck_plan_intervention_version_numero check (numero >= 1),
    constraint ck_plan_intervention_version_motif check (numero = 1 or motif is not null)
);
create index ix_plan_intervention_version_usager on plan_intervention_version (etablissement, usager_id);

-- Un élément cessé dit pourquoi; un élément atteint dit ce qui a été atteint. La clé de l'élément est
-- stable d'une version à l'autre : c'est elle qui permet de dire « modifié », « atteint » ou « cessé ».
create table plan_intervention_element (
    version_id        uuid          not null references plan_intervention_version (identifiant),
    etablissement     varchar(32)   not null,
    usager_id         uuid          not null,
    rang              integer       not null,
    element_cle       uuid          not null,
    problematique     varchar(1000) not null,
    probleme_sante_id uuid,
    objectif          varchar(1000) not null,
    moyens            varchar(2000) not null,
    echeance          date,
    resultat_attendu  varchar(1000),
    resultat_atteint  varchar(1000),
    etat              varchar(16)   not null,
    motif_cessation   varchar(500),
    primary key (version_id, rang),
    constraint uq_plan_intervention_element unique (version_id, element_cle),
    constraint ck_plan_intervention_element_etat check (etat in ('ACTIF', 'ATTEINT', 'CESSE')),
    constraint ck_plan_intervention_element_cessation check (
        (etat = 'CESSE' and motif_cessation is not null) or (etat <> 'CESSE' and motif_cessation is null)),
    constraint ck_plan_intervention_element_atteint check (etat <> 'ATTEINT' or resultat_atteint is not null)
);

-- Un partenaire est nommé en texte libre, sans référence : aucun portail partenaire n'est construit (lot I).
create table plan_intervention_responsable (
    version_id    uuid         not null references plan_intervention_version (identifiant),
    etablissement varchar(32)  not null,
    usager_id     uuid         not null,
    element_cle   uuid         not null,
    rang          integer      not null,
    nature        varchar(16)  not null,
    reference     varchar(128),
    libelle       varchar(200) not null,
    primary key (version_id, element_cle, rang),
    constraint ck_plan_intervention_responsable_nature check (nature in ('INTERVENANT', 'EQUIPE', 'PARTENAIRE')),
    constraint ck_plan_intervention_responsable_reference check (
        (nature = 'PARTENAIRE' and reference is null) or (nature <> 'PARTENAIRE' and reference is not null))
);

comment on table plan_intervention is 'Plans d''intervention d''un usager (critère 4.2 du Devis, ADR-0030) : en-tête immuable; le contenu vit dans les versions.';
comment on column plan_intervention.identifiant is 'Identifiant du plan.';
comment on column plan_intervention.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention.type_valeur_id is 'Type de plan : PTI, plan de soins, PI, PII, PSI… (valeur_referentiel.id, type type-de-plan).';
comment on column plan_intervention.titre is 'Titre du plan, tel que l''équipe le nomme.';
comment on column plan_intervention.demande_service_id is 'Demande de services d''où découle le plan (lot C), identifiant opaque sans clé étrangère; NULL si aucune.';

comment on table plan_intervention_version is 'Versions d''un plan d''intervention (critère 4.11) : une ligne par révision, contenu complet; en ajout seul.';
comment on column plan_intervention_version.identifiant is 'Identifiant de la version.';
comment on column plan_intervention_version.plan_id is 'Plan révisé (plan_intervention.identifiant).';
comment on column plan_intervention_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_version.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_version.numero is 'Rang de la version dans le plan, à partir de 1.';
comment on column plan_intervention_version.en_vigueur_le is 'Date d''entrée en vigueur, au calendrier de l''établissement; ne recule pas d''une version à la suivante.';
comment on column plan_intervention_version.auteur is 'Compte qui a enregistré la version (traçabilité; ce n''est pas une signature, critère 4.8).';
comment on column plan_intervention_version.enregistree_a is 'Instant de l''enregistrement (UTC).';
comment on column plan_intervention_version.motif is 'Motif de la révision; obligatoire à partir de la deuxième version.';

comment on table plan_intervention_element is 'Éléments d''une version de plan : problématique, objectif, moyens, échéance, résultats, état; en ajout seul.';
comment on column plan_intervention_element.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_element.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_element.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_element.rang is 'Ordre de l''élément dans la version, à partir de 1.';
comment on column plan_intervention_element.element_cle is 'Clé de l''élément, stable d''une version à l''autre.';
comment on column plan_intervention_element.problematique is 'Problématique ou besoin auquel l''élément répond, en clair.';
comment on column plan_intervention_element.probleme_sante_id is 'Problème de la liste des problèmes du dossier visé, s''il y a lieu (sante_probleme, sans clé étrangère).';
comment on column plan_intervention_element.objectif is 'Objectif visé.';
comment on column plan_intervention_element.moyens is 'Moyens et interventions retenus.';
comment on column plan_intervention_element.echeance is 'Échéance de l''objectif; NULL si aucune.';
comment on column plan_intervention_element.resultat_attendu is 'Résultat attendu.';
comment on column plan_intervention_element.resultat_atteint is 'Résultat atteint; obligatoire pour un élément atteint.';
comment on column plan_intervention_element.etat is 'ACTIF, ATTEINT ou CESSE.';
comment on column plan_intervention_element.motif_cessation is 'Motif de cessation; obligatoire pour un élément cessé, absent sinon.';

comment on table plan_intervention_responsable is 'Responsables d''un élément dans une version : intervenant, équipe ou partenaire nommé; en ajout seul.';
comment on column plan_intervention_responsable.version_id is 'Version (plan_intervention_version.identifiant).';
comment on column plan_intervention_responsable.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column plan_intervention_responsable.usager_id is 'Usager visé par le plan (usager.identifiant).';
comment on column plan_intervention_responsable.element_cle is 'Élément porté (plan_intervention_element.element_cle de la même version).';
comment on column plan_intervention_responsable.rang is 'Ordre du responsable pour l''élément, à partir de 1.';
comment on column plan_intervention_responsable.nature is 'INTERVENANT (compte), EQUIPE ou PARTENAIRE (hors établissement, nommé seulement).';
comment on column plan_intervention_responsable.reference is 'Identifiant de connexion de l''intervenant ou identifiant de l''équipe; NULL pour un partenaire.';
comment on column plan_intervention_responsable.libelle is 'Nom du responsable tel qu''on le lisait au moment de la version.';

--changeset telesoin:077-plans-d-intervention-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 4.2 et 4.11 : plans et versions en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
--
-- Mêmes deux exceptions que l'historique clinique (062), celui des tâches (067) et celui de la fiche (073),
-- aux mêmes conditions vérifiées par la base : la destruction de fin de contrat de l'établissement de la
-- ligne, et la destruction des renseignements de l'usager de la ligne sur instruction. Le paramètre seul
-- n'ouvre rien. Sous H2 (profil de développement), l'ajout seul n'est tenu que par le dépôt, qui n'offre
-- ni modification ni suppression.
create function plans_d_intervention_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'Un plan d''intervention se révise par une nouvelle version, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger plan_intervention_ajout_seul before update or delete on plan_intervention
    for each row execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_sans_troncature before truncate on plan_intervention
    for each statement execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_version_ajout_seul before update or delete on plan_intervention_version
    for each row execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_version_sans_troncature before truncate on plan_intervention_version
    for each statement execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_element_ajout_seul before update or delete on plan_intervention_element
    for each row execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_element_sans_troncature before truncate on plan_intervention_element
    for each statement execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_responsable_ajout_seul before update or delete on plan_intervention_responsable
    for each row execute function plans_d_intervention_en_ajout_seul();
create trigger plan_intervention_responsable_sans_troncature before truncate on plan_intervention_responsable
    for each statement execute function plans_d_intervention_en_ajout_seul();

comment on function plans_d_intervention_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature des plans d''intervention et de leurs versions (critères 4.2 et 4.11), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
