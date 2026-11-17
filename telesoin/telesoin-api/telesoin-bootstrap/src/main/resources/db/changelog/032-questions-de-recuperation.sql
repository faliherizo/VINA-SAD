--liquibase formatted sql

--changeset telesoin:032-recuperation-par-questions
--comment Compteur de tentatives des questions de récupération.
--
-- Table parente d'une ligne par compte : les questions elles-mêmes sont ses filles. Le verrou vit
-- ici plutôt que répété sur chaque question, parce qu'il porte sur la tentative — on répond aux
-- trois questions d'un coup —, non sur l'une d'elles.
--
-- Persisté, et non gardé en mémoire : sinon il suffirait d'attendre un déploiement pour effacer
-- cinq tentatives, et le mécanisme serait plus faible que le mot de passe qu'il sert à retrouver.
CREATE TABLE recuperation_par_questions (
    compte             VARCHAR(128) PRIMARY KEY REFERENCES compte_utilisateur (identifiant) ON DELETE CASCADE,
    echecs_consecutifs INTEGER      NOT NULL DEFAULT 0,
    verrouille_jusqua  TIMESTAMP
);

--changeset telesoin:032-rattacher-les-questions
--comment Rattache les questions à leur compteur de tentatives.
--
-- La table des questions existait déjà, rattachée directement au compte. Elle l'est désormais au
-- compteur, ce qui garantit par le schéma qu'aucune question ne subsiste sans lui — un ensemble de
-- questions sans verrou serait exactement le mécanisme faible que l'on cherche à éviter.
--
-- La table est recréée plutôt que modifiée : elle n'a jamais reçu la moindre ligne, ayant été
-- introduite au changement précédent sans écran pour l'alimenter.
DROP TABLE question_de_recuperation;

CREATE TABLE question_de_recuperation (
    compte            VARCHAR(128) NOT NULL REFERENCES recuperation_par_questions (compte) ON DELETE CASCADE,
    rang              INTEGER      NOT NULL,
    -- L'énoncé est écrit par la personne : une liste imposée pousse vers « nom de jeune fille de
    -- votre mère », dont la réponse figure dans un acte d'état civil.
    enonce            VARCHAR(255) NOT NULL,
    -- La réponse n'est jamais conservée, seulement son empreinte. En clair, ces réponses seraient
    -- lisibles par qui accède à la base — et elles sont souvent réutilisées ailleurs.
    empreinte_reponse VARCHAR(255) NOT NULL,
    PRIMARY KEY (compte, rang)
);
