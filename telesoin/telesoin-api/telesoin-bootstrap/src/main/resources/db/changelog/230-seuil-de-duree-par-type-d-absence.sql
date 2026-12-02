--liquibase formatted sql

--changeset telesoin:230-seuil-de-duree-par-type-d-absence
--comment US-584 (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0186) : seuil de durée par type d'absence, transfert de charge temporaire borné à la période d'une absence, et retour d'un transfert temporaire; en ajout seul.
--
-- Le seuil est un attribut du référentiel « type-d-absence », réglé par l'établissement sans livraison. Les valeurs
-- semées avant cette version reçoivent le seuil par défaut (cinq jours), comme une valeur semée par le code; une
-- valeur qui le porte déjà n'est pas touchée.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'seuilDeTransfertJours', '5'
from valeur_referentiel v
where v.type_cle = 'type-d-absence'
  and not exists (select 1 from attribut_referentiel a where a.valeur_id = v.id and a.cle = 'seuilDeTransfertJours');

-- Un transfert déjà consigné reste tel quel : sans dernier jour, il est sans terme; il ne rend rien.
alter table transfert_de_charge add column jusqu_au date;
alter table transfert_de_charge add column retour_de uuid references transfert_de_charge (identifiant);
alter table transfert_de_charge add constraint ck_transfert_de_charge_jusqu_au
    check (jusqu_au is null or jusqu_au >= date_effet);
-- Un transfert temporaire se rend une fois : la base le garantit même sous deux retours simultanés.
alter table transfert_de_charge add constraint uq_transfert_de_charge_retour_de unique (retour_de);

comment on column transfert_de_charge.jusqu_au is 'Dernier jour, compris, d''un transfert temporaire borné à la période d''une absence (US-584); NULL pour un transfert sans terme.';
comment on column transfert_de_charge.retour_de is 'Transfert temporaire que ce transfert rend à l''intervenant de retour (transfert_de_charge.identifiant); NULL sinon.';
