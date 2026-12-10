--liquibase formatted sql

--changeset telesoin:248-signature-de-l-usager-sur-place
--comment Critère 7.6 du Devis (ADR-0209, US-606) : la signature de l'usager faite sur place dans une session du fournisseur de signature nomme son enveloppe.
--
-- La table reste en ajout seul et cloisonnée par établissement (143, telesoin_cloisonner) : une colonne de plus n'y
-- change rien. Une signature sur place n'a pas de tracé; l'enveloppe n'accompagne qu'une signature de l'usager.
alter table preuve_de_confirmation add column enveloppe varchar(100);
alter table preuve_de_confirmation add constraint ck_preuve_de_confirmation_enveloppe check (enveloppe is null or (
    mecanisme = 'SIGNATURE_DE_L_USAGER' and trace is null and length(trim(enveloppe)) > 0));

comment on column preuve_de_confirmation.enveloppe is 'Enveloppe du fournisseur de signature quand l''usager, ou son représentant, a signé sur place dans sa session intégrée (ADR-0209); NULL pour un tracé ou un nom tapé sur l''appareil.';
