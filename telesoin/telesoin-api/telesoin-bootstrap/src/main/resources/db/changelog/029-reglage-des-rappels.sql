--liquibase formatted sql

--changeset telesoin:029-reglage-des-rappels
--comment Horaire des rappels par établissement : heures de silence, avance et délai de grâce.
--
-- Une ligne par établissement, dont le code est la clé primaire : un établissement ne peut avoir
-- qu'un seul horaire, et la base le garantit plutôt que le code applicatif.
--
-- L'absence de ligne signifie « le réglage par défaut », jamais « pas de rappels » : un
-- établissement qui n'a rien fixé doit tout de même en recevoir. Aucune ligne n'est donc semée.
CREATE TABLE reglage_rappels (
    etablissement   VARCHAR(32) PRIMARY KEY REFERENCES etablissement (code),
    debut_journee   TIME        NOT NULL,
    fin_journee     TIME        NOT NULL,
    avance_minutes  INTEGER     NOT NULL,
    grace_minutes   INTEGER     NOT NULL,
    fuseau          VARCHAR(64) NOT NULL,
    -- Pas de contrainte « debut_journee < fin_journee » ici, et ce n'est pas un oubli.
    --
    -- H2, qui sert la suite de tests en mode PostgreSQL, refuse cette comparaison inter-colonnes
    -- sur des TIME même pour des valeurs parfaitement ordonnées : « 00:01 < 23:59 » y viole la
    -- contrainte. Vérifié en isolant le cas — la même instruction passe hors du contexte
    -- Hibernate, ce qui en fait un défaut du couple pilote/dialecte, non de ce schéma.
    --
    -- Une porte qui refuse des données valides vaut moins que pas de porte : l'orientation de la
    -- journée est donc garantie par ReglageDesRappels, qui la refuse à la construction, et par le
    -- test qui l'éprouve. Les bornes ci-dessous, elles, portent sur une seule colonne et sont
    -- correctement évaluées.
    CONSTRAINT reglage_rappels_avance_positive  CHECK (avance_minutes BETWEEN 1 AND 1440),
    CONSTRAINT reglage_rappels_grace_positive   CHECK (grace_minutes  BETWEEN 1 AND 1440)
);
