--liquibase formatted sql

--changeset vina:011-objets-connectes
--comment: Appairage des objets connectés et archivage des trames — section 9 de l'avis.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — objets connectés
--
-- Deux tables, et une seule idée : une trame ne porte que le numéro de série de
-- l'appareil qui l'a émise. C'est l'appairage qui dit à quel usager elle
-- appartient. Un appareil qui connaîtrait son porteur serait un appareil dont
-- la perte divulgue une identité.
--
-- `appairage_appareil` conserve son historique plutôt que d'être écrasé : les
-- mesures reçues pendant la validité d'un appairage restent ainsi attribuables
-- après une réattribution, ce qu'une suppression rendrait impossible.
--
-- `trame_objet_connecte` est en ajout seul. Conserver la trame brute est ce qui
-- permet de rejouer un décodage après correction d'un défaut : sans elle, une
-- erreur de décodeur est définitive et les mesures fausses qu'elle a produites
-- restent au dossier sans moyen de les rétablir.
-- ---------------------------------------------------------------------------

create table appairage_appareil (
    identifiant     uuid         primary key,
    numero_de_serie varchar(64)  not null,
    code_modele     varchar(64)  not null,
    usager_id       uuid         not null,
    etablissement   varchar(32)  not null,
    appaire_par     varchar(128) not null,
    appaire_a       timestamp    not null,
    termine_a       timestamp,
    motif_de_fin    varchar(512)
);

create index idx_appairage_usager on appairage_appareil (etablissement, usager_id, appaire_a desc);
create index idx_appairage_etablissement on appairage_appareil (etablissement, appaire_a desc);

create table trame_objet_connecte (
    identifiant     uuid          primary key,
    numero_de_serie varchar(64)   not null,
    code_modele     varchar(64)   not null,
    etablissement   varchar(32)   not null,
    charge          varchar(4000),
    recue_a         timestamp     not null,
    resultat        varchar(512)  not null
);

create index idx_trame_appareil on trame_objet_connecte (etablissement, numero_de_serie, recue_a desc);
create index idx_trame_periode on trame_objet_connecte (etablissement, recue_a desc);

--changeset vina:011-appairage-unique-postgres dbms:postgresql
--comment: Un appareil n'a qu'un appairage actif à la fois — index partiel PostgreSQL.
-- ---------------------------------------------------------------------------
-- La contrainte est portée par la base et non par le seul code : deux trames
-- simultanées pourraient sinon créer deux appairages concurrents, et les mesures
-- suivantes partiraient au hasard vers l'un ou l'autre dossier.
--
-- L'index est partiel — il ne porte que sur les appairages ouverts —, ce que H2
-- ne sait pas exprimer. Le changeset est donc limité à PostgreSQL, qui est le
-- moteur de production ; H2 ne sert qu'aux tests, où la vérification du cas
-- d'utilisation suffit, et où la contrainte réelle est éprouvée par le test
-- d'intégration sur PostgreSQL.
-- ---------------------------------------------------------------------------
create unique index idx_appairage_actif_unique
    on appairage_appareil (numero_de_serie) where termine_a is null;

--changeset vina:011-appairage-index-h2 dbms:h2
--comment: Index non unique équivalent sur H2, qui ignore les index partiels.
create index idx_appairage_actif on appairage_appareil (numero_de_serie, termine_a);
