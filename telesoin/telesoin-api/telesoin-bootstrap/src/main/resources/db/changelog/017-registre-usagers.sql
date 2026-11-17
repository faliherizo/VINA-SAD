--liquibase formatted sql

--changeset vina:017-registre-usagers
--comment: Registre des usagers — création, rapatriement du dossier clinique, import de fichier.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — registre des usagers
--
-- Cette table manquait, et son absence se voyait partout : un épisode de suivi
-- s'ouvrait sur un identifiant technique qu'il fallait connaître par avance, la
-- recherche de cohorte ne pouvait porter que sur un code de protocole faute de
-- nom à chercher, et aucun écran ne permettait de créer une personne. En
-- pratique, la plateforme ne savait suivre que des usagers déjà présents en
-- base — c'est-à-dire ceux des données de démonstration.
--
-- Deux décisions structurent la table :
--
--   * l'identité de rapprochement est le **numéro d'assurance maladie**, non le
--     nom. Deux personnes portent le même nom, une même personne en change, et
--     l'orthographe varie d'un système à l'autre. Le NAM est unique, contrôlé
--     par un chiffre de validation, et c'est celui que porte le dossier clinique
--     de l'Établissement ;
--
--   * l'**identifiant technique demeure** la clé primaire. C'est lui que
--     référencent les mesures, les alertes et les consentements : corriger un
--     NAM mal saisi ne doit pas rompre ces liens, ni scinder en deux
--     l'historique clinique d'une personne.
--
-- Le NAM est conservé sans mise en forme — douze caractères, sans tirets — pour
-- que la comparaison soit exacte : le même numéro écrit « ABCD-1234-5678 » et
-- « ABCD12345678 » produirait deux fiches, et les mesures d'une même personne se
-- répartiraient entre elles.
--
-- La colonne `source` dit d'où vient la fiche. Elle change ce qu'on peut en
-- conclure : une fiche rapatriée du dossier clinique porte l'identité que
-- l'Établissement tient pour vraie, une fiche saisie porte ce qu'une personne a
-- compris au téléphone. Le jour où deux fiches se contredisent, cette colonne
-- dit laquelle croire.
-- ---------------------------------------------------------------------------

create table usager (
    identifiant     uuid         primary key,
    etablissement   varchar(32)  not null,
    nam             varchar(12)  not null,
    nom             varchar(120) not null,
    prenom          varchar(120) not null,
    date_naissance  date         not null,
    telephone       varchar(40),
    courriel        varchar(254),
    source          varchar(32)  not null,
    creee_a         timestamp    not null,
    creee_par       varchar(128) not null,
    modifiee_a      timestamp
);

-- Un numéro d'assurance maladie identifie une personne, et une seule, au sein
-- d'un établissement. Sans cette contrainte, un import relancé deux fois créerait
-- deux fiches pour la même personne, et le défaut ne se découvrirait qu'au moment
-- d'analyser — trop tard pour le défaire.
create unique index ux_usager_nam on usager (etablissement, nam);

-- La recherche porte sur le nom, le prénom ou le numéro : c'est l'accès à
-- optimiser, et il est toujours borné à l'établissement.
create index idx_usager_recherche on usager (etablissement, nom, prenom);
