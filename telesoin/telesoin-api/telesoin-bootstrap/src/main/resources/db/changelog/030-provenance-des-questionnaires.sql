--liquibase formatted sql

--changeset telesoin:030-provenance-des-questionnaires
--comment D'où vient un questionnaire, et à quelles conditions il peut servir (section 10.3).
--
-- Clé composite (établissement, code) : deux CIUSSS nomment volontiers leur instrument de la même
-- façon, et la provenance de l'un n'engage pas l'autre.
--
-- Aucune ligne n'est semée. L'absence d'entrée signifie « rien n'a été déclaré », ce qui se
-- distingue de « libre de droits » — c'est le sens de la valeur A_ETABLIR, et les confondre
-- reviendrait à traiter l'ignorance comme une autorisation.
CREATE TABLE provenance_questionnaire (
    etablissement VARCHAR(32)  NOT NULL REFERENCES etablissement (code),
    code          VARCHAR(64)  NOT NULL,
    licence       VARCHAR(32)  NOT NULL,
    source        VARCHAR(200),
    reference     VARCHAR(400),
    confirme_par  VARCHAR(64),
    confirme_a    TIMESTAMP,
    PRIMARY KEY (etablissement, code),
    -- Un droit confirmé sans auteur ni date ne prouve rien : c'est l'imputation qui en fait une
    -- pièce opposable. Les deux colonnes vont donc ensemble, ou pas du tout.
    CONSTRAINT provenance_questionnaire_imputation
        CHECK ((confirme_par IS NULL) = (confirme_a IS NULL))
);
