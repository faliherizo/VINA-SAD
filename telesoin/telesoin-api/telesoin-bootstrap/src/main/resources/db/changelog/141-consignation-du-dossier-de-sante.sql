--liquibase formatted sql

--changeset telesoin:141-consignation-du-dossier-de-sante
--comment Critère 4.1 du Devis (US-452) : les volets du dossier de santé — problèmes, allergies, médication, consultations — se règlent par champ d'exercice comme les notes, les formulaires, les plans et les mesures.
--
-- Les natures PROBLEME_DE_SANTE, ALLERGIE, MEDICATION et CONSULTATION s'ajoutent à celles qu'une règle de
-- consignation peut porter (085, 099); leur référence est le volet entier (« volet »). Aucune règle n'est semée :
-- sans règle, la permission seule décide, comme avant — le partage des volets entre champs d'exercice est une
-- décision de l'établissement. Aucune table nouvelle : le cloisonnement (130) et l'ajout seul (085) restent ceux
-- de regle_de_consignation.
alter table regle_de_consignation drop constraint ck_regle_de_consignation_nature;
alter table regle_de_consignation add constraint ck_regle_de_consignation_nature check (nature in (
    'TYPE_DE_NOTE', 'FICHE_DE_FORMULAIRE', 'TYPE_DE_PLAN', 'PARAMETRE_DE_MESURE',
    'PROBLEME_DE_SANTE', 'ALLERGIE', 'MEDICATION', 'CONSULTATION'));

comment on column regle_de_consignation.nature is 'TYPE_DE_NOTE (référence : valeur_referentiel.id du type-d-intervention), FICHE_DE_FORMULAIRE (référence : code du formulaire), TYPE_DE_PLAN (référence : valeur_referentiel.id du type-de-plan), PARAMETRE_DE_MESURE (référence : nom du paramètre mesuré), ou PROBLEME_DE_SANTE, ALLERGIE, MEDICATION, CONSULTATION (référence : « volet », le volet entier du dossier de santé).';
comment on column regle_de_consignation.reference is 'Type d''information visé : identifiant de la valeur du type de note ou de plan, code du formulaire, nom du paramètre, ou « volet » pour un volet du dossier de santé.';
