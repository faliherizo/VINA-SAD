--liquibase formatted sql

--changeset telesoin:242-modules-d-origine-deja-en-vigueur
--comment US-104 / ADR-0005, correction : les modules qu'offrent les migrations 035 et 205 sont en vigueur dès l'installation, quel que soit le fuseau de l'établissement.
--
-- Les migrations 035 et 205 datent l'activation de « current_date », c'est-à-dire du jour au fuseau de la session
-- PostgreSQL — UTC sur Azure comme dans les conteneurs d'essai. Or une activation s'ouvre à minuit au fuseau de
-- l'établissement (GardeDesModules, DYN-05) : entre 19 h et minuit à Québec, le jour UTC a déjà changé, et une base
-- installée à cette heure n'offrait aucun module avant le lendemain (constaté en intégration continue).
--
-- La date reculée d'un jour couvre tout fuseau. Seules les lignes de l'installation sont visées : celles datées du
-- jour où 035 ou 205 s'est exécutée, ce jour-là seulement. Une base déjà en service n'est pas touchée — sa date
-- d'installation est passée, et ses activations ultérieures relèvent de l'exploitation.
update tenant_module
set effectif_du = effectif_du - 1
where effectif_du = current_date
  and exists (select 1
              from databasechangelog c
              where c.id in ('035-continuite-des-etablissements-existants', '205-modules-de-la-demonstration')
                and c.dateexecuted::date = current_date);
--rollback select 1;
