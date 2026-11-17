--liquibase formatted sql

--changeset vina:021-locataires
--comment: Inventaire des établissements locataires.
-- ---------------------------------------------------------------------------
-- Le cloisonnement multi-établissement existait — chaque table porte son
-- établissement, chaque requête le filtre — mais le locataire lui-même
-- n'existait nulle part : c'était une chaîne portée par un en-tête HTTP.
--
-- Deux conséquences que cette table referme : aucun inventaire des
-- établissements raccordés, et aucun moyen d'en suspendre un. Un locataire
-- suspendu conserve ses données ; seules ses sessions cessent de s'ouvrir.
-- ---------------------------------------------------------------------------
create table locataire (
    identifiant  varchar(32)  primary key,
    nom          varchar(180) not null,
    region       varchar(120),
    raccorde_a   timestamp    not null,
    actif        boolean      not null default true
);

--changeset vina:021-comptes
--comment: Comptes d'accès — l'identité cesse de voyager dans un en-tête.
-- ---------------------------------------------------------------------------
-- Jusqu'ici, l'identité et surtout l'établissement arrivaient dans des en-têtes
-- « X-Telesoin-* ». Le cloisonnement était donc rigoureux en base et ouvert à la
-- porte : il suffisait de changer un en-tête pour lire les dossiers d'un autre
-- établissement.
--
-- L'établissement est désormais une colonne de cette table, jamais une donnée
-- fournie par l'appelant.
--
-- L'identifiant de connexion est unique sur TOUTE la plateforme, non par
-- établissement : sans quoi il faudrait demander son établissement à
-- l'utilisateur avant de savoir qui il est, ce que personne ne fait de mémoire.
--
-- Le mot de passe n'est jamais stocké : seule son empreinte, calculée hors du
-- domaine par un algorithme qu'on doit pouvoir remplacer quand ses paramètres de
-- coût auront vieilli.
-- ---------------------------------------------------------------------------
create table compte_utilisateur (
    identifiant           varchar(128) primary key,
    -- Identité sous laquelle le compte agit dans le domaine, distincte de son identifiant de
    -- connexion. C'est ce qui permet à un usager de se connecter : le domaine le reconnaît en
    -- comparant l'identifiant de l'appelant à celui de son dossier — un UUID —, et personne
    -- n'ouvre une session en tapant « 11111111-1111-4111-8111-111111111111 ».
    identifiant_metier    varchar(128) not null,
    etablissement         varchar(32)  not null,
    nom_affichage         varchar(180) not null,
    empreinte_mot_de_passe varchar(120) not null,
    actif                 boolean      not null default true,
    echecs_consecutifs    integer      not null default 0,
    verrouille_jusqua     timestamp,
    derniere_connexion    timestamp,
    mot_de_passe_a_changer boolean     not null default false,
    creee_a               timestamp    not null
);

create index idx_compte_etablissement on compte_utilisateur (etablissement);

-- Un compte porte au moins un rôle ; la table fille les énumère. Une colonne
-- unique à valeurs séparées par des virgules se serait requêtée par « like », et
-- « ROLE_TS_PARC » y aurait trouvé « ROLE_TS_PARCOURS ».
create table compte_role (
    compte varchar(128) not null,
    role   varchar(64)  not null,
    primary key (compte, role)
);
