--liquibase formatted sql

--changeset telesoin:271-cloisonnement-du-retrait-des-gabarits dbms:postgresql splitStatements:false
--comment Critère 13.9 (ADR-0090) : la table gabarit_de_note_retrait (258, US-615) porte une colonne etablissement mais n'avait pas reçu sa politique; relevé par CloisonnementEnProfondeurSurPostgresTest pendant US-609-b. Sans effet si la politique existe déjà.
select telesoin_cloisonner('gabarit_de_note_retrait');
