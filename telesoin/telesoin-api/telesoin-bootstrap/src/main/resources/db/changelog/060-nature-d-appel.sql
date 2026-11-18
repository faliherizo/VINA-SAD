--liquibase formatted sql

--changeset telesoin:060-nature-d-appel-postgres dbms:postgresql
--comment FONC-T03 : semence des natures d'appel (ex-énumération NatureAppel) pour chaque établissement.
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select gen_random_uuid(), e.code, 'nature-d-appel', s.code, null, s.ordre, true
from etablissement e
cross join (values ('SUIVI_PROGRAMME', 0), ('REPONSE_A_UNE_ALERTE', 1), ('DEMANDE_DE_LUSAGER', 2), ('ACCOMPAGNEMENT', 3)) as s (code, ordre);

--changeset telesoin:060-nature-d-appel-h2 dbms:h2
--comment Même semence, sous H2 (profil de développement).
insert into valeur_referentiel (id, etablissement, type_cle, code, parent_id, ordre, actif)
select random_uuid(), e.code, 'nature-d-appel', s.code, null, s.ordre, true
from etablissement e
cross join (values ('SUIVI_PROGRAMME', 0), ('REPONSE_A_UNE_ALERTE', 1), ('DEMANDE_DE_LUSAGER', 2), ('ACCOMPAGNEMENT', 3)) as s (code, ordre);

--changeset telesoin:060-nature-d-appel-libelles-attributs-et-donnees
--comment Libellés et attribut « réservée à l'équipe » des natures semées; les appels passent du code au référentiel, sans perte.
insert into libelle_referentiel (valeur_id, langue, libelle)
select v.id, s.langue, s.libelle
from valeur_referentiel v
join (values
    ('SUIVI_PROGRAMME', 'fr-CA', 'Suivi programmé'), ('SUIVI_PROGRAMME', 'en-CA', 'Scheduled follow-up'),
    ('REPONSE_A_UNE_ALERTE', 'fr-CA', 'Réponse à une alerte'), ('REPONSE_A_UNE_ALERTE', 'en-CA', 'Alert response'),
    ('DEMANDE_DE_LUSAGER', 'fr-CA', 'Demande de l''usager'), ('DEMANDE_DE_LUSAGER', 'en-CA', 'Patient request'),
    ('ACCOMPAGNEMENT', 'fr-CA', 'Accompagnement ou enseignement'), ('ACCOMPAGNEMENT', 'en-CA', 'Coaching or teaching')
) as s (code, langue, libelle) on s.code = v.code
where v.type_cle = 'nature-d-appel';

-- L'attribut porte la décision que l'énumération codait : seule la demande de l'usager s'ouvre
-- sans l'équipe. Il est semé explicitement, valeur par valeur, plutôt que laissé au défaut.
insert into attribut_referentiel (valeur_id, cle, valeur)
select v.id, 'reserveeALEquipe', s.reservee
from valeur_referentiel v
join (values
    ('SUIVI_PROGRAMME', 'true'), ('REPONSE_A_UNE_ALERTE', 'true'),
    ('DEMANDE_DE_LUSAGER', 'false'), ('ACCOMPAGNEMENT', 'true')
) as s (code, reservee) on s.code = v.code
where v.type_cle = 'nature-d-appel';

alter table session_appel add column nature_valeur_id uuid;

update session_appel
set nature_valeur_id = (
    select v.id from valeur_referentiel v
    where v.etablissement = session_appel.etablissement
      and v.type_cle = 'nature-d-appel'
      and v.code = session_appel.nature);

-- Un appel dont le code ne trouverait pas sa valeur ferait échouer ce NOT NULL : la migration
-- s'arrête plutôt que de perdre la nature d'un appel passé.
alter table session_appel alter column nature_valeur_id set not null;

alter table session_appel add constraint fk_session_appel_nature
    foreign key (nature_valeur_id) references valeur_referentiel (id);

alter table session_appel drop column nature;

comment on column session_appel.nature_valeur_id is 'Nature de l''appel (valeur_referentiel.id, type nature-d-appel).';
