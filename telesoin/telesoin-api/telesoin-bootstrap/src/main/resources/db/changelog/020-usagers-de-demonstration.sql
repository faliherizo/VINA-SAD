--liquibase formatted sql

--changeset vina:020-usagers-de-demonstration contextFilter:demo
--comment: Les cinq personnes suivies existent enfin au registre, sous leur propre identifiant.
-- ---------------------------------------------------------------------------
-- Le registre et les épisodes de suivi étaient deux populations qui ne s'étaient
-- jamais rencontrées : les cinq usagers suivis n'avaient aucune fiche, et les
-- fiches créées par les imports portaient des identifiants qu'aucun suivi ne
-- référençait.
--
-- La cohorte n'affichait donc que des identifiants techniques — « 1111…1111 » —
-- et le sélecteur d'usager, dont le but est précisément d'éviter la saisie d'un
-- identifiant, n'en présentait pas d'autres. La fonction existait ; personne ne
-- pouvait la démontrer.
--
-- Les identités sont celles de l'annuaire de démonstration du dossier clinique :
-- la même personne s'y retrouve sous le même numéro d'assurance maladie, ce qui
-- rend le rapprochement observable de bout en bout.
--
-- Insertion idempotente : une base de démonstration déjà utilisée peut porter une
-- fiche créée par un import d'essai sous le même numéro d'assurance maladie, et
-- l'index unique (établissement, NAM) ferait alors échouer le démarrage. La
-- personne suivie reste dans ce cas sans fiche — ce que l'écran dit, et qui est
-- vrai — plutôt que d'écraser une donnée qu'un utilisateur a peut-être créée.
-- ---------------------------------------------------------------------------

insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance,
                    telephone, courriel, source, creee_a, creee_par, modifiee_a)
select '11111111-1111-4111-8111-111111111111', 'SQ-CN', 'TREL48031212', 'Tremblay', 'Louise', date '1948-03-12',
       '418-555-0148', null, 'DOSSIER_CLINIQUE', current_timestamp - interval '10' day,
       'agent.inscription', null
where not exists (
    select 1 from usager
    where etablissement = 'SQ-CN' and (nam = 'TREL48031212' or identifiant = '11111111-1111-4111-8111-111111111111'));

insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance,
                    telephone, courriel, source, creee_a, creee_par, modifiee_a)
select '22222222-2222-4222-8222-222222222222', 'SQ-AT', 'GAGR52110518', 'Gagnon', 'Robert', date '1952-11-05',
       '418-555-0152', null, 'DOSSIER_CLINIQUE', current_timestamp - interval '10' day,
       'agent.inscription', null
where not exists (
    select 1 from usager
    where etablissement = 'SQ-AT' and (nam = 'GAGR52110518' or identifiant = '22222222-2222-4222-8222-222222222222'));

insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance,
                    telephone, courriel, source, creee_a, creee_par, modifiee_a)
select '33333333-3333-4333-8333-333333333333', 'SQ-CN', 'BOUS73062012', 'Boucher', 'Sophie', date '1973-06-20',
       '581-555-0173', null, 'SAISIE_MANUELLE', current_timestamp - interval '10' day,
       'agent.inscription', null
where not exists (
    select 1 from usager
    where etablissement = 'SQ-CN' and (nam = 'BOUS73062012' or identifiant = '33333333-3333-4333-8333-333333333333'));

insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance,
                    telephone, courriel, source, creee_a, creee_par, modifiee_a)
select '44444444-4444-4444-8444-444444444444', 'SQ-CN', 'COTM60071513', 'Côté', 'Marguerite', date '1960-07-15',
       '418-555-0160', null, 'FICHIER', current_timestamp - interval '10' day,
       'agent.inscription', null
where not exists (
    select 1 from usager
    where etablissement = 'SQ-CN' and (nam = 'COTM60071513' or identifiant = '44444444-4444-4444-8444-444444444444'));

insert into usager (identifiant, etablissement, nam, nom, prenom, date_naissance,
                    telephone, courriel, source, creee_a, creee_par, modifiee_a)
select '55555555-5555-4555-8555-555555555555', 'SQ-AT', 'ROYN90101013', 'Roy', 'Nathalie', date '1990-10-10',
       '581-555-0190', null, 'FICHIER', current_timestamp - interval '10' day,
       'agent.inscription', null
where not exists (
    select 1 from usager
    where etablissement = 'SQ-AT' and (nam = 'ROYN90101013' or identifiant = '55555555-5555-4555-8555-555555555555'));
