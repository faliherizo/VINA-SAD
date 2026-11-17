--liquibase formatted sql

--changeset telesoin:052-destruction-des-cycles-de-vie-postgres dbms:postgresql splitStatements:false
--comment FONC-S07 / DYN-08 : les versions de cycles de vie d'un établissement s'effacent avec lui au terme du contrat.

-- Une version publiée reste immuable : jamais modifiée, et supprimée seulement par la destruction de
-- fin de contrat de son établissement (instruction consignée, établissement clôturé, annoncée dans la
-- transaction — mêmes conditions que le journal, 051). Elle appartient à l'établissement, porte des
-- identifiants de comptes (publie_par) et a été remise dans le paquet de fin de contrat.
create or replace function cycle_de_vie_en_ajout_seul() returns trigger language plpgsql as $$
declare
    ligne jsonb;
    etablissement_de_la_ligne varchar;
begin
    if tg_op = 'DELETE' then
        ligne := to_jsonb(old);
        etablissement_de_la_ligne := coalesce(ligne ->> 'etablissement',
            (select v.etablissement from cycle_de_vie_version v where v.id::text = ligne ->> 'version_id'));
        if destruction_de_fin_de_contrat_en_cours(etablissement_de_la_ligne) then
            return old;
        end if;
    end if;
    raise exception 'Une version publiée de cycle de vie est immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;
