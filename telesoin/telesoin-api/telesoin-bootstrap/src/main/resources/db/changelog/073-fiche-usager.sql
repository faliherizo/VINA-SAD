--liquibase formatted sql

--changeset telesoin:073-fiche-usager
--comment Lot B1 (critères 3.2 à 3.5 du Devis, ADR-0026) : fiche usager SAD, historique de la fiche en ajout seul, consignes de sécurité, index de recherche.
--
-- La fiche complète l'identité du registre (usager, 017) sans la dupliquer : numéro de dossier, langue,
-- préférences, adresses structurées, personnes-ressources sans compte, identifiants sources. Rien
-- d'existant n'est réécrit et aucune valeur n'est inventée : un usager existant n'a pas de fiche tant
-- que personne ne l'a remplie.
--
-- Chaque table porte l'établissement et l'usager : l'export complet l'emporte, la destruction de fin de
-- contrat et la destruction ciblée d'un usager l'effacent sans classement particulier
-- (PerimetreDeLExport, PerimetreDeLaDestruction). Comme pour rattachement_usager (071), aucune clé
-- étrangère vers usager — aucune donnée de l'usager n'en porte (051) — et aucune clé composite : l'ordre
-- de la destruction ne suit que les clés d'une colonne.
--
-- Langue, types d'adresse, liens, rôles, systèmes sources et catégories de consigne sont des valeurs de
-- référentiel (valeur_referentiel, 037), semées à la première lecture (ConfigurationReferentiels).

create table fiche_usager (
    usager_id        uuid          primary key,
    etablissement    varchar(32)   not null references etablissement (code),
    version          integer       not null,
    numero_dossier   varchar(32),
    langue_valeur_id uuid          references valeur_referentiel (id),
    preferences      varchar(1000),
    constraint uq_fiche_usager_numero_dossier unique (etablissement, numero_dossier),
    constraint ck_fiche_usager_version check (version >= 1)
);

create table fiche_usager_adresse (
    usager_id          uuid         not null references fiche_usager (usager_id),
    etablissement      varchar(32)  not null,
    rang               integer      not null,
    type_valeur_id     uuid         not null references valeur_referentiel (id),
    adresse_civique    varchar(200) not null,
    complement         varchar(100),
    municipalite       varchar(120) not null,
    province           varchar(60),
    code_postal        varchar(7),
    lieu_de_prestation boolean      not null,
    indications        varchar(500),
    primary key (usager_id, rang)
);
create index ix_fiche_usager_adresse_code_postal on fiche_usager_adresse (etablissement, code_postal);

create table fiche_usager_personne_ressource (
    usager_id      uuid         not null references fiche_usager (usager_id),
    etablissement  varchar(32)  not null,
    rang           integer      not null,
    nom            varchar(120) not null,
    lien_valeur_id uuid         not null references valeur_referentiel (id),
    role_valeur_id uuid         not null references valeur_referentiel (id),
    telephone      varchar(40),
    courriel       varchar(254),
    primary key (usager_id, rang),
    constraint ck_personne_ressource_joignable check (telephone is not null or courriel is not null)
);

-- Un identifiant source ne désigne qu'un usager par système dans l'établissement : c'est ce qui en fait
-- un identifiant, et l'index unique sert aussi la recherche exacte (critère 3.3).
create table fiche_usager_identifiant_source (
    usager_id         uuid        not null references fiche_usager (usager_id),
    etablissement     varchar(32) not null,
    rang              integer     not null,
    systeme_valeur_id uuid        not null references valeur_referentiel (id),
    valeur            varchar(64) not null,
    primary key (usager_id, rang),
    constraint uq_identifiant_source unique (etablissement, systeme_valeur_id, valeur)
);
create index ix_identifiant_source_valeur on fiche_usager_identifiant_source (etablissement, valeur);

-- Historique de la fiche (critère 3.4, ADR-0018) : une ligne par modification, une ligne par champ
-- changé, valeurs avant et après en clair. Il ne dépend pas de fiche_usager : l'identité du registre
-- s'historise aussi, pour des usagers qui n'ont pas encore de fiche SAD. Le numéro est unique par
-- usager : deux modifications concurrentes ne prennent pas le même rang.
create table fiche_usager_version (
    identifiant   uuid         primary key,
    usager_id     uuid         not null,
    etablissement varchar(32)  not null references etablissement (code),
    numero        integer      not null,
    auteur        varchar(128) not null,
    survenue_a    timestamp    not null,
    constraint uq_fiche_usager_version unique (usager_id, numero)
);
create index ix_fiche_usager_version_etablissement on fiche_usager_version (etablissement, usager_id);

create table fiche_usager_changement (
    version_id    uuid           not null references fiche_usager_version (identifiant),
    usager_id     uuid           not null,
    etablissement varchar(32)    not null,
    champ         varchar(40)    not null,
    avant         varchar(16000),
    apres         varchar(16000),
    primary key (version_id, champ)
);

-- Consignes de sécurité (critère 3.5) : retirées, jamais supprimées. Le retrait se fait d'un coup —
-- auteur, instant et motif ensemble — et une seule fois.
create table consigne_securite (
    identifiant         uuid          primary key,
    usager_id           uuid          not null,
    etablissement       varchar(32)   not null references etablissement (code),
    categorie_valeur_id uuid          not null references valeur_referentiel (id),
    texte               varchar(1000) not null,
    debut               date          not null,
    fin                 date,
    auteur              varchar(128)  not null,
    consignee_a         timestamp     not null,
    retiree_par         varchar(128),
    retiree_a           timestamp,
    motif_retrait       varchar(500),
    constraint ck_consigne_securite_periode check (fin is null or fin >= debut),
    constraint ck_consigne_securite_retrait check (
        (retiree_par is null and retiree_a is null and motif_retrait is null)
        or (retiree_par is not null and retiree_a is not null and motif_retrait is not null))
);
create index ix_consigne_securite_usager on consigne_securite (etablissement, usager_id);

-- Recherche par date de naissance (critère 3.3); le nom, le prénom et le NAM ont déjà les leurs (017).
create index ix_usager_date_naissance on usager (etablissement, date_naissance);

comment on table fiche_usager is 'Fiche SAD d''un usager : ce qui complète l''identité du registre (critère 3.2 du Devis, ADR-0026).';
comment on column fiche_usager.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager.version is 'Nombre de révisions de la fiche; refuse l''écrasement d''une saisie concurrente.';
comment on column fiche_usager.numero_dossier is 'Numéro de dossier de l''établissement, en majuscules; unique dans l''établissement.';
comment on column fiche_usager.langue_valeur_id is 'Langue de communication (valeur_referentiel.id, type langue); NULL si inconnue.';
comment on column fiche_usager.preferences is 'Préférences de l''usager : moment des visites, façon d''être joint.';

comment on table fiche_usager_adresse is 'Adresses de l''usager, en champs structurés, géocodables (aucune coordonnée calculée).';
comment on column fiche_usager_adresse.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_adresse.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_adresse.rang is 'Ordre de l''adresse dans la fiche, à partir de 1.';
comment on column fiche_usager_adresse.type_valeur_id is 'Nature de l''adresse (valeur_referentiel.id, type type-d-adresse).';
comment on column fiche_usager_adresse.adresse_civique is 'Numéro civique et rue.';
comment on column fiche_usager_adresse.complement is 'Appartement, unité ou case postale.';
comment on column fiche_usager_adresse.municipalite is 'Municipalité.';
comment on column fiche_usager_adresse.province is 'Province, si précisée.';
comment on column fiche_usager_adresse.code_postal is 'Code postal canadien, forme A1A 1A1.';
comment on column fiche_usager_adresse.lieu_de_prestation is 'Vrai pour l''adresse où les services sont rendus; une seule par fiche.';
comment on column fiche_usager_adresse.indications is 'Indications d''accès : entrée, stationnement, code de porte.';

comment on table fiche_usager_personne_ressource is 'Personnes-ressources de l''usager, sans compte sur la plateforme.';
comment on column fiche_usager_personne_ressource.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_personne_ressource.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_personne_ressource.rang is 'Ordre de la personne dans la fiche, à partir de 1.';
comment on column fiche_usager_personne_ressource.nom is 'Nom de la personne-ressource.';
comment on column fiche_usager_personne_ressource.lien_valeur_id is 'Lien avec l''usager (valeur_referentiel.id, type lien-avec-l-usager).';
comment on column fiche_usager_personne_ressource.role_valeur_id is 'Rôle auprès de l''usager (valeur_referentiel.id, type role-de-personne-ressource).';
comment on column fiche_usager_personne_ressource.telephone is 'Téléphone de la personne-ressource.';
comment on column fiche_usager_personne_ressource.courriel is 'Courriel de la personne-ressource.';

comment on table fiche_usager_identifiant_source is 'Identifiants de l''usager dans d''autres systèmes (I-CLSC, IPM…), saisis; aucun connecteur.';
comment on column fiche_usager_identifiant_source.usager_id is 'Usager (fiche_usager.usager_id).';
comment on column fiche_usager_identifiant_source.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_identifiant_source.rang is 'Ordre de l''identifiant dans la fiche, à partir de 1.';
comment on column fiche_usager_identifiant_source.systeme_valeur_id is 'Système qui a attribué l''identifiant (valeur_referentiel.id, type systeme-source).';
comment on column fiche_usager_identifiant_source.valeur is 'L''identifiant tel que ce système l''écrit.';

comment on table fiche_usager_version is 'Historique de la fiche d''un usager (critère 3.4) : une ligne par modification; en ajout seul.';
comment on column fiche_usager_version.identifiant is 'Identifiant de la modification.';
comment on column fiche_usager_version.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager_version.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_version.numero is 'Rang de la modification dans l''historique de l''usager, à partir de 1.';
comment on column fiche_usager_version.auteur is 'Compte auteur de la modification.';
comment on column fiche_usager_version.survenue_a is 'Instant de la modification (UTC).';

comment on table fiche_usager_changement is 'Champs changés par une modification de la fiche, valeurs avant et après en clair; en ajout seul.';
comment on column fiche_usager_changement.version_id is 'Modification (fiche_usager_version.identifiant).';
comment on column fiche_usager_changement.usager_id is 'Usager (usager.identifiant).';
comment on column fiche_usager_changement.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column fiche_usager_changement.champ is 'Champ changé (nom, adresses, langue…).';
comment on column fiche_usager_changement.avant is 'Valeur avant, en clair; NULL si le champ était vide.';
comment on column fiche_usager_changement.apres is 'Valeur après, en clair; NULL si le champ a été vidé.';

comment on table consigne_securite is 'Consignes ou interventions requises pour une prestation sécuritaire (critère 3.5); retirées, jamais supprimées.';
comment on column consigne_securite.identifiant is 'Identifiant de la consigne.';
comment on column consigne_securite.usager_id is 'Usager (usager.identifiant).';
comment on column consigne_securite.etablissement is 'Établissement propriétaire de la donnée (etablissement.code).';
comment on column consigne_securite.categorie_valeur_id is 'Catégorie (valeur_referentiel.id, type categorie-de-consigne-de-securite).';
comment on column consigne_securite.texte is 'Texte de la consigne.';
comment on column consigne_securite.debut is 'Premier jour de validité.';
comment on column consigne_securite.fin is 'Dernier jour de validité; NULL si non connu.';
comment on column consigne_securite.auteur is 'Compte qui a consigné.';
comment on column consigne_securite.consignee_a is 'Instant de la consigne (UTC).';
comment on column consigne_securite.retiree_par is 'Compte qui a retiré la consigne; NULL si elle ne l''est pas.';
comment on column consigne_securite.retiree_a is 'Instant du retrait (UTC).';
comment on column consigne_securite.motif_retrait is 'Motif du retrait, obligatoire.';

--changeset telesoin:073-fiche-usager-recherche-postgres dbms:postgresql
--comment Critère 3.3 : le nom, le prénom et l'adresse se cherchent par leur début, sans égard à la casse; ces index servent ces préfixes.
create index ix_usager_nom_minuscules on usager (etablissement, lower(nom) text_pattern_ops);
create index ix_usager_prenom_minuscules on usager (etablissement, lower(prenom) text_pattern_ops);
create index ix_fiche_usager_adresse_civique on fiche_usager_adresse (etablissement, lower(adresse_civique) text_pattern_ops);
create index ix_fiche_usager_adresse_municipalite on fiche_usager_adresse (etablissement, lower(municipalite) text_pattern_ops);

--changeset telesoin:073-fiche-usager-recherche-h2 dbms:h2
--comment Critère 3.3 : H2 n'indexe pas d'expression; index ordinaires sur les colonnes cherchées.
create index ix_fiche_usager_adresse_civique on fiche_usager_adresse (etablissement, adresse_civique);
create index ix_fiche_usager_adresse_municipalite on fiche_usager_adresse (etablissement, municipalite);

--changeset telesoin:073-fiche-usager-ajout-seul-postgres dbms:postgresql splitStatements:false
--comment Critères 3.4 et 3.5 : historique de la fiche en ajout seul et consignes retirées sans être réécrites, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) effacent.
--
-- Mêmes deux exceptions que l'historique clinique (062) et celui des tâches (067), aux mêmes conditions
-- vérifiées par la base. Une consigne admet une seule mise à jour : l'inscription de son retrait,
-- quand elle n'est pas déjà retirée, sans toucher à rien de ce qui a été consigné.
create function historique_de_la_fiche_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    end if;
    raise exception 'L''historique de la fiche est en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

create trigger fiche_usager_version_ajout_seul before update or delete on fiche_usager_version
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger fiche_usager_version_sans_troncature before truncate on fiche_usager_version
    for each statement execute function historique_de_la_fiche_en_ajout_seul();
create trigger fiche_usager_changement_ajout_seul before update or delete on fiche_usager_changement
    for each row execute function historique_de_la_fiche_en_ajout_seul();
create trigger fiche_usager_changement_sans_troncature before truncate on fiche_usager_changement
    for each statement execute function historique_de_la_fiche_en_ajout_seul();

create function consigne_retiree_sans_reecriture() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement)
           or destruction_d_usager_en_cours(old.etablissement, old.usager_id) then
            return old;
        end if;
    elsif tg_op = 'UPDATE' then
        if old.retiree_a is null and new.retiree_a is not null
           and (new.identifiant, new.usager_id, new.etablissement, new.categorie_valeur_id, new.texte, new.debut,
                new.fin, new.auteur, new.consignee_a)
               is not distinct from
               (old.identifiant, old.usager_id, old.etablissement, old.categorie_valeur_id, old.texte, old.debut,
                old.fin, old.auteur, old.consignee_a) then
            return new;
        end if;
    end if;
    raise exception 'Une consigne de sécurité se retire une fois, sans être réécrite ni supprimée : % refusé.', tg_op;
end;
$$;

create trigger consigne_securite_retrait_seul before update or delete on consigne_securite
    for each row execute function consigne_retiree_sans_reecriture();
create trigger consigne_securite_sans_troncature before truncate on consigne_securite
    for each statement execute function consigne_retiree_sans_reecriture();

comment on function historique_de_la_fiche_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature de l''historique de la fiche usager (critère 3.4), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
comment on function consigne_retiree_sans_reecriture() is 'N''admet sur une consigne de sécurité que l''inscription unique de son retrait (critère 3.5); la suppression seulement par une destruction sur instruction en cours.';
