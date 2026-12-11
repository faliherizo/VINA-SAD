--liquibase formatted sql

-- ---------------------------------------------------------------------------------------------------------------------
-- 308 — L'état de la Security Policy du cloisonnement, lisible du rôle applicatif (critère 13.9; ADR-0090, ADR-0223,
--       ADR-0228; US-609-g)
--
-- Au démarrage, GardeDuCloisonnement vérifie sur une connexion de l'application que le prédicat de filtre de la
-- politique est actif sur dbo.usager — l'équivalent de row_security_active() sur PostgreSQL. Le catalogue
-- (sys.security_policies, sys.security_predicates) ne montre la politique qu'à qui en a la définition, et la 270 refuse
-- au rôle applicatif tout droit sur le schéma du cloisonnement (deny control, qui emporte view definition) : la garde
-- ne verrait aucune politique. Cette fonction répond pour lui, sous les droits de son propriétaire, par oui ou non :
-- elle ne montre aucune définition, et ne lève rien.
-- ---------------------------------------------------------------------------------------------------------------------

--changeset telesoin:308-filtre-de-cloisonnement-actif dbms:mssql splitStatements:false
--comment Critère 13.9 : vrai si un prédicat de filtre d'une politique active vise la table nommée.
create function dbo.filtre_de_cloisonnement_actif(@table nvarchar(256))
returns bit
with execute as owner
as
begin
    if exists (select 1 from sys.security_policies p
                 join sys.security_predicates s on s.object_id = p.object_id
                where p.is_enabled = 1 and s.predicate_type = 0 and s.target_object_id = object_id(@table))
        return 1;
    return 0;
end;

--changeset telesoin:308-filtre-de-cloisonnement-actif-execute dbms:mssql
--comment La garde du démarrage appelle la fonction sous le compte de l'application.
grant execute on dbo.filtre_de_cloisonnement_actif to telesoin_application;
