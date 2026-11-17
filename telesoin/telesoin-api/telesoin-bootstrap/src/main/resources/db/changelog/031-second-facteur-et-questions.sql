--liquibase formatted sql

--changeset telesoin:031-second-facteur
--comment Second facteur d'authentification (TOTP) et questions de récupération.
--
-- Une ligne par compte, dont l'identifiant de connexion est la clé primaire : un compte n'a qu'un
-- second facteur, et la base le garantit plutôt que le code applicatif.
--
-- L'absence de ligne signifie « aucun second facteur », ce qui est le cas de départ de tous les
-- comptes. Le facteur se déploie donc par vagues, sans migration de données : rien à semer.
CREATE TABLE second_facteur (
    compte              VARCHAR(128) PRIMARY KEY REFERENCES compte_utilisateur (identifiant) ON DELETE CASCADE,
    -- Le secret est la clef du facteur : qui le lit peut produire les codes. Il n'est jamais rendu
    -- par l'interface après l'inscription, et il disparaît avec le compte.
    secret              VARCHAR(128) NOT NULL,
    etat                VARCHAR(32)  NOT NULL,
    -- Dernier pas accepté : c'est ce qui interdit de rejouer un code pendant sa tranche. Persisté,
    -- et non gardé en mémoire, sinon un redémarrage rouvrirait le code qu'on vient de consommer —
    -- au pire moment, puisqu'un déploiement est précisément quand on regarde ailleurs.
    dernier_pas         BIGINT,
    echecs_consecutifs  INTEGER      NOT NULL DEFAULT 0,
    verrouille_jusqua   TIMESTAMP  
);

--changeset telesoin:031-codes-de-secours
--comment Codes de secours du second facteur, empreints et à usage unique.
--
-- Table séparée plutôt que colonne multivaluée : un code se consomme individuellement, et une
-- suppression de ligne dit exactement cela. Les empreintes seules y figurent — conservées en clair,
-- ces codes vaudraient le second facteur lui-même pour qui lit la base.
CREATE TABLE code_de_secours (
    compte    VARCHAR(128) NOT NULL REFERENCES second_facteur (compte) ON DELETE CASCADE,
    empreinte VARCHAR(255) NOT NULL,
    PRIMARY KEY (compte, empreinte)
);

--changeset telesoin:031-questions-de-recuperation
--comment Questions de récupération, rédigées par la personne elle-même.
--
-- La question est écrite par l'intéressé, non choisie dans une liste : une liste imposée pousse
-- vers « nom de jeune fille de votre mère », dont la réponse se trouve. La réponse est empreinte
-- comme un mot de passe — elle ne se relit pas, ni par nous, ni par qui lit la base.
--
-- Ces questions n'ouvrent aucune session : elles gagent une demande de récupération que
-- l'administration achève. C'est délibéré, et documenté dans la décision d'architecture : une
-- connaissance partagée n'est pas un facteur d'authentification.
CREATE TABLE question_de_recuperation (
    compte             VARCHAR(128) NOT NULL REFERENCES compte_utilisateur (identifiant) ON DELETE CASCADE,
    rang               INTEGER      NOT NULL,
    question           VARCHAR(255) NOT NULL,
    empreinte_reponse  VARCHAR(255) NOT NULL,
    PRIMARY KEY (compte, rang)
);
