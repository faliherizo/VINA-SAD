--liquibase formatted sql

--changeset telesoin:244-jours-feries-administres
--comment Devis 14.1 et 14.8 (ADR-0192) : les jours fériés du contrat, que les heures de soutien et le préavis des travaux sautent, passent du réglage de déploiement à une liste que l'exploitation tient.
--
-- Commune à la plateforme : ni établissement, ni cloisonnement. La liste de départ est celle que le réglage
-- telesoin.billetterie.jours-feries portait par défaut — les jours fériés du Québec de 2026 et 2027 (Loi sur les
-- normes du travail, art. 60; Loi sur la fête nationale) — pour que rien ne change au passage. L'exploitation la
-- prolonge et la remplace par le calendrier convenu avec l'organisme.
create table jour_ferie (
    jour         date          primary key,
    libelle      varchar(120)  not null,
    libelle_en   varchar(120),
    inscrit_par  varchar(128)  not null,
    inscrit_a    timestamp     not null,
    constraint ck_jour_ferie_libelle check (length(trim(libelle)) > 0)
);

comment on table jour_ferie is 'Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : exclus des heures de soutien et du préavis des travaux; communs à la plateforme, tenus par l''exploitation.';
comment on column jour_ferie.jour is 'Le jour férié.';
comment on column jour_ferie.libelle is 'Son nom, en français.';
comment on column jour_ferie.libelle_en is 'Son nom en anglais; vide s''il n''est pas rédigé.';
comment on column jour_ferie.inscrit_par is 'Compte d''exploitation qui l''a inscrit; « liquibase » pour la liste de départ.';
comment on column jour_ferie.inscrit_a is 'Inscription (UTC).';

insert into jour_ferie (jour, libelle, libelle_en, inscrit_par, inscrit_a) values
    ('2026-01-01', 'Jour de l''An', 'New Year''s Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-04-03', 'Vendredi saint', 'Good Friday', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-05-18', 'Journée nationale des patriotes', 'National Patriots'' Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-06-24', 'Fête nationale du Québec', 'Quebec National Holiday', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-07-01', 'Fête du Canada', 'Canada Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-09-07', 'Fête du Travail', 'Labour Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-10-12', 'Action de grâce', 'Thanksgiving', 'liquibase', '2026-12-05 00:00:00'),
    ('2026-12-25', 'Noël', 'Christmas Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-01-01', 'Jour de l''An', 'New Year''s Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-03-26', 'Vendredi saint', 'Good Friday', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-05-24', 'Journée nationale des patriotes', 'National Patriots'' Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-06-24', 'Fête nationale du Québec', 'Quebec National Holiday', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-07-01', 'Fête du Canada', 'Canada Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-09-06', 'Fête du Travail', 'Labour Day', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-10-11', 'Action de grâce', 'Thanksgiving', 'liquibase', '2026-12-05 00:00:00'),
    ('2027-12-25', 'Noël', 'Christmas Day', 'liquibase', '2026-12-05 00:00:00');
--rollback drop table jour_ferie;
