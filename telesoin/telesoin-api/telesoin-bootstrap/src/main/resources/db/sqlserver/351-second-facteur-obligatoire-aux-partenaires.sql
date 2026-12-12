--liquibase formatted sql

--changeset telesoin:351-second-facteur-obligatoire-aux-partenaires dbms:mssql splitStatements:false
--comment Pendant SQL Server de la 350 (US-624, addenda no 3 Q16, ADR-0234) : pour chaque type dont la version en vigueur n'exigeait aucun second facteur, une version suivante, publiée par la plateforme, exige l'application d'authentification. Aucune version n'est réécrite (ajout seul).
insert into regles_type_partenaire (etablissement, type_valeur_id, version, regles, motif, signe_par, signe_le)
select r.etablissement, r.type_valeur_id, r.version + 1,
       json_modify(json_modify(r.regles, '$.secondFacteurExige', null), '$.secondFacteur',
                   N'APPLICATION_D_AUTHENTIFICATION'),
       N'Addenda no 3 (Q16) : tout compte de partenaire exige un second facteur. Le type n''en exigeait aucun : '
           + N'il exige désormais une application d''authentification (US-624, ADR-0234).',
       N'plateforme', sysutcdatetime()
from regles_type_partenaire r
where r.version = (select max(d.version) from regles_type_partenaire d
                   where d.etablissement = r.etablissement and d.type_valeur_id = r.type_valeur_id)
  and json_value(r.regles, '$.secondFacteurExige') = 'false';

exec sys.sp_updateextendedproperty N'MS_Description', N'Règles de cette version : objet JSON (fonctions, renseignements, piecesVisibles, piecesDeposables, dureeMaximaleDuMandat, secondFacteur, plages, comptesMaximum, approbationDesServicesDeclares); une limite nulle veut dire « sans limite ». secondFacteur nomme le facteur exigé, jamais « aucun » (ADR-0234); les versions antérieures à US-624 portent secondFacteurExige et se relisent avec le facteur de la plateforme.', N'SCHEMA', N'dbo', N'TABLE', N'regles_type_partenaire', N'COLUMN', N'regles';
