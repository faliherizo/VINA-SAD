--liquibase formatted sql

--changeset vina:024-consentements-aide-de-demonstration contextFilter:demo
--comment: Décisions de démonstration sur l'aide automatisée — dont un refus, qui doit se voir.
-- ---------------------------------------------------------------------------
-- Sans décision consignée, aucune lecture n'est produite : c'est la règle, et
-- une base de démonstration où personne n'a consenti donnerait à croire que la
-- fonction ne marche pas.
--
-- Une personne refuse (Nathalie Roy) et une autre accepte la relecture mais
-- refuse que ses données quittent l'établissement (Sophie Boucher). Ce n'est
-- pas une coquetterie de jeu d'essai : ce sont les deux cas que l'écran doit
-- savoir montrer, et qu'aucune démonstration où tout le monde dit oui ne
-- mettrait à l'épreuve.
--
-- Insertion idempotente : une base de démonstration déjà utilisée peut porter
-- une décision prise à l'écran, qui doit primer sur celle-ci.
-- ---------------------------------------------------------------------------

insert into consentement_aide_automatisee (usager_id, etablissement, accorde,
                                           redacteur_distant_autorise, decide_a, recueilli_par, note)
select '11111111-1111-4111-8111-111111111111', 'SQ-CN', true, true,
       current_timestamp - interval '9' day, 'inf.tremblay',
       'Explication donnée au domicile, en présence de sa fille.'
where not exists (select 1 from consentement_aide_automatisee
                  where usager_id = '11111111-1111-4111-8111-111111111111');

insert into consentement_aide_automatisee (usager_id, etablissement, accorde,
                                           redacteur_distant_autorise, decide_a, recueilli_par, note)
select '22222222-2222-4222-8222-222222222222', 'SQ-AT', true, true,
       current_timestamp - interval '9' day, 'inf.abitibi', null
where not exists (select 1 from consentement_aide_automatisee
                  where usager_id = '22222222-2222-4222-8222-222222222222');

insert into consentement_aide_automatisee (usager_id, etablissement, accorde,
                                           redacteur_distant_autorise, decide_a, recueilli_par, note)
select '33333333-3333-4333-8333-333333333333', 'SQ-CN', true, false,
       current_timestamp - interval '8' day, 'inf.tremblay',
       'Accepte la relecture, refuse que ses données sortent de l''établissement.'
where not exists (select 1 from consentement_aide_automatisee
                  where usager_id = '33333333-3333-4333-8333-333333333333');

insert into consentement_aide_automatisee (usager_id, etablissement, accorde,
                                           redacteur_distant_autorise, decide_a, recueilli_par, note)
select '44444444-4444-4444-8444-444444444444', 'SQ-CN', true, true,
       current_timestamp - interval '7' day, 'inf.tremblay', null
where not exists (select 1 from consentement_aide_automatisee
                  where usager_id = '44444444-4444-4444-8444-444444444444');

insert into consentement_aide_automatisee (usager_id, etablissement, accorde,
                                           redacteur_distant_autorise, decide_a, recueilli_par, note)
select '55555555-5555-4555-8555-555555555555', 'SQ-AT', false, false,
       current_timestamp - interval '6' day, 'inf.abitibi',
       'Refuse toute relecture automatisée de son dossier.'
where not exists (select 1 from consentement_aide_automatisee
                  where usager_id = '55555555-5555-4555-8555-555555555555');
