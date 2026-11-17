--liquibase formatted sql

--changeset vina:016-regles-sur-reponse
--comment: Alertes combinant une mesure physiologique et une réponse à un questionnaire — §10.2.
-- ---------------------------------------------------------------------------
-- VINA TÉLÉSOIN — règles d'alerte portant sur une réponse
--
-- La section 10.2 de l'avis demande de « combiner des mesures physiologiques et
-- des réponses à des questionnaires ». Le modèle portait bien une conjonction,
-- mais aucune règle ne savait lire une réponse, et la conjonction n'était ni
-- persistable ni éditable : l'exigence n'était donc satisfaite nulle part.
--
-- Ce qui est ajouté n'est pas un arbre booléen général. Un constructeur
-- d'expressions n'est jamais rempli correctement par un pilote clinique, et sa
-- représentation demanderait une table récursive. La combinaison utile s'écrit
-- en une ligne :
--
--   « saturation hors des seuils de l'usager
--     ET essoufflement déclaré nettement accru dans les 24 dernières heures »
--
-- Le drapeau « exige_mesure_hors_seuil » distingue les deux emplois :
--
--   * faux — le symptôme déclaré suffit à alerter ;
--   * vrai — il faut en outre que la mesure reçue soit hors des bornes
--     personnalisées de l'usager. C'est ce qui sépare une décompensation d'une
--     plainte sur une mesure normale, et évite de noyer les alertes qui comptent.
--
-- La fenêtre est obligatoire côté domaine : sans elle, une réponse donnée trois
-- semaines plus tôt armerait la règle indéfiniment, et l'alerte se déclencherait
-- sur une mesure sans rapport avec l'épisode qui l'avait motivée.
-- ---------------------------------------------------------------------------

alter table regle_alerte add column code_questionnaire varchar(64);
alter table regle_alerte add column code_question varchar(64);
alter table regle_alerte add column reponses_declenchantes varchar(512);
alter table regle_alerte add column exige_mesure_hors_seuil boolean;

alter table protocole_brouillon_regle add column code_questionnaire varchar(64);
alter table protocole_brouillon_regle add column code_question varchar(64);
alter table protocole_brouillon_regle add column reponses_declenchantes varchar(512);
alter table protocole_brouillon_regle add column exige_mesure_hors_seuil boolean;

-- Une règle « sur réponse » sans question observée ne se déclencherait jamais :
-- l'auteur la croirait active, et personne ne serait alerté. La base refuse
-- cette incohérence plutôt que de la laisser vivre silencieusement.
alter table regle_alerte add constraint ck_regle_sur_reponse_complete
    check (type_regle <> 'SUR_REPONSE'
        or (code_questionnaire is not null and code_question is not null
            and reponses_declenchantes is not null and fenetre_secondes is not null));
