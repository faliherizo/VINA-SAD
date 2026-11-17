--liquibase formatted sql

--changeset vina:015-profils-utilisateur
--comment: Nom affiché, métier et photo — ce qu'une personne montre d'elle aux autres.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — profils d'utilisateur
--
-- Un usager âgé qui reçoit un appel de « inf.tremblay » ne sait pas qui
-- l'appelle. Un visage et « Infirmière Tremblay, infirmière » le lui disent.
-- C'est la différence entre décrocher et laisser sonner.
--
-- Deux propriétés à préserver :
--
--   * le profil n'est **jamais** une source d'autorisation. Il est modifiable
--     par son titulaire, et une donnée qu'on se donne à soi-même ne peut pas
--     décider de ce à quoi on a droit. La colonne `profession` est un
--     renseignement d'affichage, pas une habilitation ;
--
--   * la photo conservée n'est **jamais** le fichier reçu. Elle est décodée,
--     recadrée, réduite et ré-encodée en PNG par l'adaptateur. Ce traitement
--     efface les métadonnées de prise de vue — dont les coordonnées GPS, qui
--     sont le plus souvent celles du domicile de l'usager. Conserver le fichier
--     d'origine reviendrait à publier son adresse à son entourage soignant sans
--     qu'il l'ait décidé.
--
-- La photo est stockée en base : quelques centaines de kilo-octets par
-- personne, sur un pilote de quatre cents usagers, tiennent sans difficulté.
-- Un service de stockage d'objets ajouterait un composant à exploiter, à
-- sauvegarder et à sécuriser pour un volume que la base absorbe sans le sentir.
-- ---------------------------------------------------------------------------

-- Le type binaire diffère entre les deux moteurs, et Hibernate valide le schéma
-- au démarrage : « bytea » sur PostgreSQL, « varbinary » sur H2. Une seule
-- déclaration ferait échouer l'un ou l'autre — la construction s'arrêterait sur
-- un écart de dialecte, non sur un défaut du code.
create table profil_utilisateur (
    identifiant_utilisateur varchar(128) primary key,
    etablissement           varchar(32)  not null,
    nom_affichage           varchar(120) not null,
    profession              varchar(32)  not null,
    precision_profession    varchar(120),
    photo_type              varchar(32),
    photo_deposee_a         timestamp,
    modifie_a               timestamp
);

-- La liste des correspondants d'un dossier demande les profils d'un lot de
-- personnes, restreint à l'établissement : c'est l'accès à optimiser.
create index idx_profil_etablissement on profil_utilisateur (etablissement);

--changeset vina:015-profil-photo-postgres dbms:postgresql
alter table profil_utilisateur add column photo bytea;

--changeset vina:015-profil-photo-h2 dbms:h2
alter table profil_utilisateur add column photo varbinary(1048576);

--changeset vina:015-profil-contrainte-photo
-- Une photo sans type serait inaffichable, et un type sans photo désignerait un
-- contenu qui n'existe pas. Les deux vont ensemble, ou aucun.
alter table profil_utilisateur add constraint ck_profil_photo_complete
    check ((photo is null and photo_type is null and photo_deposee_a is null)
        or (photo is not null and photo_type is not null and photo_deposee_a is not null));
