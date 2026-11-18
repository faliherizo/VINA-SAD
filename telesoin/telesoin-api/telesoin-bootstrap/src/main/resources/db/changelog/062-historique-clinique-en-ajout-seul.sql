--liquibase formatted sql

--changeset telesoin:062-historique-clinique-en-ajout-seul-fonctions-postgres dbms:postgresql splitStatements:false
--comment FONC-T02 : transitions d'alerte et de suivi, éléments de synthèse en ajout seul, imposé par la base; seules les destructions sur instruction (FONC-S06, FONC-S07) les effacent.
--
-- Jusqu'ici, l'enregistrement d'une alerte, d'un épisode ou d'une synthèse effaçait puis réinsérait
-- toute sa collection (orphanRemoval) : contenu conservé, identifiants renouvelés. Le dépôt n'écrit
-- plus que les lignes nouvelles; la base refuse désormais toute modification et toute suppression
-- ordinaire de ces lignes. Aucune donnée n'est déplacée ni réécrite par cette migration.
--
-- Deux suppressions restent admises, les seules que le contrat exige (10.23.06) :
--  * la destruction de FIN DE CONTRAT de l'établissement de la ligne, aux conditions du journal (051) :
--    instruction de portée ETABLISSEMENT consignée, non exécutée, établissement clôturé, annoncée
--    dans la transaction par « telesoin.destruction_en_cours »;
--  * la destruction des renseignements d'UN USAGER sur instruction (FONC-S06), aux mêmes conditions
--    transposées : instruction de portée USAGER consignée, non exécutée, pour l'établissement et
--    l'usager mêmes de la ligne, annoncée de la même façon. Contrairement au journal, ces lignes sont
--    des renseignements de l'usager : elles disparaissent avec lui.
-- Le paramètre seul n'ouvre rien : la base vérifie l'instruction qu'il désigne.

create function destruction_d_usager_en_cours(etablissement_vise varchar, usager_vise uuid) returns boolean
    language plpgsql stable as $$
declare
    annoncee text := current_setting('telesoin.destruction_en_cours', true);
begin
    if etablissement_vise is null or usager_vise is null or annoncee is null or annoncee !~ '^[0-9a-f-]{36}$' then
        return false;
    end if;
    return exists (select 1 from instruction_destruction i
                   where i.identifiant = annoncee::uuid
                     and i.portee = 'USAGER'
                     and i.etablissement = etablissement_vise
                     and i.usager = usager_vise
                     and not exists (select 1 from journal_effacement j where j.instruction = i.identifiant));
end;
$$;

-- Les tables d'historique n'ont ni établissement ni usager : ils se lisent sur le parent, encore
-- présent puisque l'effaceur supprime les tables filles avant leurs parents (OrdreDeDestruction).
create function historique_clinique_en_ajout_seul() returns trigger language plpgsql as $$
declare
    ligne jsonb;
    etablissement_de_la_ligne varchar;
    usager_de_la_ligne uuid;
begin
    if tg_op = 'DELETE' then
        ligne := to_jsonb(old);
        select proprietaire.etablissement, proprietaire.usager_id
          into etablissement_de_la_ligne, usager_de_la_ligne
          from (select a.etablissement, a.usager_id from alerte a
                 where a.id = (ligne ->> 'alerte_id')::uuid
                union all
                select e.etablissement, e.usager_id from episode_suivi e
                 where e.id = (ligne ->> 'episode_id')::uuid
                union all
                select s.etablissement, s.usager_id from synthese_clinique s
                 where s.identifiant = (ligne ->> 'synthese_id')::uuid
                union all
                select s.etablissement, s.usager_id from synthese_piste p
                  join synthese_clinique s on s.identifiant = p.synthese_id
                 where p.identifiant = (ligne ->> 'piste_id')::uuid) proprietaire;
        if destruction_de_fin_de_contrat_en_cours(etablissement_de_la_ligne)
           or destruction_d_usager_en_cours(etablissement_de_la_ligne, usager_de_la_ligne) then
            return old;
        end if;
    end if;
    raise exception 'L''historique clinique est en ajout seul, chaque ligne immuable : % refusé sur %.', tg_op, tg_table_name;
end;
$$;

--changeset telesoin:062-historique-clinique-en-ajout-seul-declencheurs-postgres dbms:postgresql
--comment FONC-T02 : déclencheurs « ajout seul » des six tables d'historique clinique, et leur description au dictionnaire.
create trigger alerte_transition_ajout_seul before update or delete on alerte_transition
    for each row execute function historique_clinique_en_ajout_seul();
create trigger alerte_transition_sans_troncature before truncate on alerte_transition
    for each statement execute function historique_clinique_en_ajout_seul();
create trigger episode_suivi_transition_ajout_seul before update or delete on episode_suivi_transition
    for each row execute function historique_clinique_en_ajout_seul();
create trigger episode_suivi_transition_sans_troncature before truncate on episode_suivi_transition
    for each statement execute function historique_clinique_en_ajout_seul();
create trigger synthese_observation_ajout_seul before update or delete on synthese_observation
    for each row execute function historique_clinique_en_ajout_seul();
create trigger synthese_observation_sans_troncature before truncate on synthese_observation
    for each statement execute function historique_clinique_en_ajout_seul();
create trigger synthese_piste_ajout_seul before update or delete on synthese_piste
    for each row execute function historique_clinique_en_ajout_seul();
create trigger synthese_piste_sans_troncature before truncate on synthese_piste
    for each statement execute function historique_clinique_en_ajout_seul();
create trigger synthese_piste_element_ajout_seul before update or delete on synthese_piste_element
    for each row execute function historique_clinique_en_ajout_seul();
create trigger synthese_piste_element_sans_troncature before truncate on synthese_piste_element
    for each statement execute function historique_clinique_en_ajout_seul();
create trigger synthese_recommandation_ajout_seul before update or delete on synthese_recommandation
    for each row execute function historique_clinique_en_ajout_seul();
create trigger synthese_recommandation_sans_troncature before truncate on synthese_recommandation
    for each statement execute function historique_clinique_en_ajout_seul();

comment on function destruction_d_usager_en_cours(varchar, uuid) is 'Vrai si la transaction exécute l''instruction de destruction de portée USAGER, consignée et non exécutée, de cet établissement et de cet usager (FONC-S06).';
comment on function historique_clinique_en_ajout_seul() is 'Refuse toute modification, suppression ou troncature de l''historique clinique (FONC-T02), sauf la suppression par une destruction sur instruction en cours (FONC-S06, FONC-S07).';
comment on table alerte_transition is 'Historique des changements d''état d''une alerte; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on table episode_suivi_transition is 'Historique des changements d''état d''un épisode de suivi; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on table synthese_observation is 'Observation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on table synthese_piste is 'Piste d''interprétation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on table synthese_piste_element is 'Élément à l''appui d''une piste; en ajout seul, chaque ligne immuable (FONC-T02).';
comment on table synthese_recommandation is 'Recommandation d''une synthèse; en ajout seul, chaque ligne immuable (FONC-T02).';
