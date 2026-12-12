--liquibase formatted sql

--changeset telesoin:350-second-facteur-obligatoire-aux-partenaires dbms:postgresql
--comment US-624 (critères 8.2 et 8.3; addenda no 3, Q16; ADR-0234) : tout compte de partenaire exige un second facteur. Les règles par type sont en ajout seul (Liquibase 191) : aucune version n'est réécrite. Pour chaque type dont la version en vigueur n'exigeait aucun second facteur, une version suivante est publiée par la plateforme, identique à la précédente sauf le second facteur, qui devient le facteur de la plateforme (application d'authentification).
insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, signe_par, signe_le)
select r.etablissement, r.type_valeur_id, r.version + 1,
       ((r.regles::jsonb - 'secondFacteurExige')
           || jsonb_build_object('secondFacteur', 'APPLICATION_D_AUTHENTIFICATION'))::text,
       'Addenda no 3 (Q16) : tout compte de partenaire exige un second facteur. Le type n''en exigeait aucun : '
           || 'il exige désormais une application d''authentification (US-624, ADR-0234).',
       'plateforme', now() at time zone 'UTC'
from regles_type_partenaire r
where r.version = (select max(d.version) from regles_type_partenaire d
                   where d.etablissement = r.etablissement and d.type_valeur_id = r.type_valeur_id)
  and r.regles::jsonb ->> 'secondFacteurExige' = 'false';

comment on column regles_type_partenaire.regles is 'Règles de cette version : objet JSON (fonctions, renseignements, piecesVisibles, piecesDeposables, dureeMaximaleDuMandat, secondFacteur, plages, comptesMaximum, approbationDesServicesDeclares); une limite nulle veut dire « sans limite ». secondFacteur nomme le facteur exigé, jamais « aucun » (ADR-0234); les versions antérieures à US-624 portent secondFacteurExige et se relisent avec le facteur de la plateforme.';
