--liquibase formatted sql

--changeset telesoin:174-lecture-des-tentatives-sur-compte-inconnu
--comment Devis 18.13 (US-508, ADR-0130) : le registre des tentatives sur compte inconnu se lit par période, les plus récentes d'abord; l'index sert ce filtre et cet ordre.
create index ix_tentative_sur_compte_inconnu_survenue on tentative_sur_compte_inconnu (survenue_a desc, identifiant);
