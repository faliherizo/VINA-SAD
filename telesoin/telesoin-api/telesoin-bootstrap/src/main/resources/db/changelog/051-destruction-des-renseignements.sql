--liquibase formatted sql

--changeset telesoin:051-destruction-des-renseignements
--comment FONC-S06, FONC-S07 (Contrat 10.23.06 a) et b), annexes A et C) : instructions de destruction et journal d'effacement.
--
-- Trois tables en ajout seul. L'instruction ne change jamais après sa consignation; son exécution est
-- un fait distinct, le journal d'effacement, qui la référence. Le journal est conservé au moins 3 ans
-- (annexe 10.23.06 A) : aucune destruction ne l'atteint, pas même celle de son établissement — c'est
-- la preuve que la destruction a eu lieu, et ce qu'il contient (noms de tables, nombres de lignes,
-- empreintes, comptes de l'exploitation) ne permet de reconstituer aucun renseignement.

create table instruction_destruction (
    identifiant    uuid         primary key,
    etablissement  varchar(32)  not null references etablissement (code),
    portee         varchar(16)  not null check (portee in ('USAGER', 'ETABLISSEMENT')),
    usager         uuid,
    donnee_par     varchar(300) not null,
    recue_le       date         not null,
    echeance       date         not null,
    consignee_par  varchar(100) not null,
    consignee_a    timestamp    not null,
    constraint instruction_destruction_usager_selon_portee check ((portee = 'USAGER') = (usager is not null))
);

create index ix_instruction_destruction_etablissement on instruction_destruction (etablissement, consignee_a desc);

create table journal_effacement (
    instruction        uuid         primary key references instruction_destruction (identifiant),
    etablissement      varchar(32)  not null references etablissement (code),
    executee_par       varchar(100) not null,
    debut              timestamp    not null,
    fin                timestamp    not null,
    methode            text         not null,
    conserver_jusqu_au date         not null
);

create table journal_effacement_table (
    instruction   uuid         not null references journal_effacement (instruction),
    etablissement varchar(32)  not null references etablissement (code),
    nom_table     varchar(128) not null,
    sort          varchar(16)  not null check (sort in ('EFFACEE', 'CONSERVEE')),
    lignes        bigint,
    empreinte     varchar(64),
    restantes     bigint,
    motif         text,
    primary key (instruction, nom_table),
    constraint journal_effacement_table_selon_sort check (
        (sort = 'EFFACEE' and lignes is not null and empreinte is not null and restantes is not null and motif is null)
        or (sort = 'CONSERVEE' and motif is not null and lignes is null and empreinte is null and restantes is null))
);

comment on table instruction_destruction is 'Instruction de destruction donnée par l''organisme (Contrat 10.23.06 a) et b)), consignée par l''exploitation; en ajout seul.';
comment on column instruction_destruction.identifiant is 'Identifiant de l''instruction.';
comment on column instruction_destruction.etablissement is 'Établissement concerné (etablissement.code).';
comment on column instruction_destruction.portee is 'USAGER : renseignements d''un usager, en cours de contrat (10.23.06 a); ETABLISSEMENT : tous les renseignements, au terme du contrat (10.23.06 b).';
comment on column instruction_destruction.usager is 'Usager visé (usager.identifiant) pour une portée USAGER; vide sinon.';
comment on column instruction_destruction.donnee_par is 'Nom et fonction de la personne qui a donné l''instruction pour l''organisme.';
comment on column instruction_destruction.recue_le is 'Date de l''instruction de l''organisme.';
comment on column instruction_destruction.echeance is 'Échéance : délai fixé par l''organisme (USAGER), ou fin du contrat plus 60 jours (ETABLISSEMENT, 10.23.06 b) iv)).';
comment on column instruction_destruction.consignee_par is 'Compte de l''exploitation qui a consigné l''instruction.';
comment on column instruction_destruction.consignee_a is 'Consignation de l''instruction (UTC).';

comment on table journal_effacement is 'Journal d''effacement d''une instruction exécutée (annexe 10.23.06 A), conservé au moins 3 ans; en ajout seul.';
comment on column journal_effacement.instruction is 'Instruction exécutée (instruction_destruction.identifiant).';
comment on column journal_effacement.etablissement is 'Établissement concerné (etablissement.code).';
comment on column journal_effacement.executee_par is 'Compte de l''exploitation qui a exécuté la destruction.';
comment on column journal_effacement.debut is 'Début de l''effacement (UTC).';
comment on column journal_effacement.fin is 'Fin de l''effacement, recomptage compris (UTC).';
comment on column journal_effacement.methode is 'Méthode d''effacement réellement employée, telle qu''inscrite à l''attestation.';
comment on column journal_effacement.conserver_jusqu_au is 'Date jusqu''à laquelle le journal doit au moins être conservé (exécution plus 3 ans).';

comment on table journal_effacement_table is 'Détail du journal d''effacement : chaque table effacée (lignes, empreinte, recomptage) ou conservée (motif).';
comment on column journal_effacement_table.instruction is 'Journal d''effacement (journal_effacement.instruction).';
comment on column journal_effacement_table.etablissement is 'Établissement concerné (etablissement.code).';
comment on column journal_effacement_table.nom_table is 'Table de la base concernée.';
comment on column journal_effacement_table.sort is 'EFFACEE : lignes supprimées; CONSERVEE : table laissée, pour le motif inscrit.';
comment on column journal_effacement_table.lignes is 'Nombre de lignes supprimées (EFFACEE).';
comment on column journal_effacement_table.empreinte is 'SHA-256 du contenu des lignes supprimées, triées (EFFACEE) : preuve de ce qui a été effacé, sans en garder copie.';
comment on column journal_effacement_table.restantes is 'Lignes encore trouvées par la même sélection après la suppression; toujours 0 dans un journal inscrit.';
comment on column journal_effacement_table.motif is 'Motif de la conservation (CONSERVEE).';

--changeset telesoin:051-destruction-ajout-seul-et-levee-encadree-postgres dbms:postgresql splitStatements:false
--comment FONC-S06, FONC-S07 : registres de destruction en ajout seul; levée encadrée des verrous du journal (041) et du registre de sécurité (046) pour la seule destruction de fin de contrat.
--
-- Les verrous en ajout seul du journal d'utilisation (041) et du registre de sécurité (046) restent
-- entiers pour toute modification, toute troncature et toute suppression ordinaire. Une seule
-- suppression y est admise : celle d'une destruction de FIN DE CONTRAT en cours d'exécution, qui
-- s'annonce dans sa transaction par le paramètre local « telesoin.destruction_en_cours » et que la
-- base vérifie elle-même — une instruction de portée ETABLISSEMENT, consignée, pas encore exécutée,
-- pour l'établissement même de la ligne, et cet établissement clôturé. C'est la « procédure
-- explicite et tracée » qu'annonçait 041, non la levée du verrou : le paramètre seul n'ouvre rien.
--
-- Pourquoi ces registres sont détruits au terme du contrat : l'annexe 10.23.06 A étend l'effacement
-- aux « journaux d'activité et métadonnées », et ils ont été remis à l'organisme dans l'export
-- complet. En cours de contrat (portée USAGER), ils sont conservés : voir PerimetreDeLaDestruction.

-- Une seule destruction de fin de contrat par établissement : la seconde n'aurait rien à détruire.
-- (Index partiel, propre à PostgreSQL; le cas d'utilisation applique la même règle partout.)
create unique index uq_instruction_destruction_fin_de_contrat on instruction_destruction (etablissement)
    where portee = 'ETABLISSEMENT';

create function destruction_en_ajout_seul() returns trigger language plpgsql as $$
begin
    raise exception 'Les instructions de destruction et leurs journaux d''effacement sont en ajout seul : % refusé sur %.',
        tg_op, tg_table_name;
end;
$$;

create trigger instruction_destruction_ajout_seul before update or delete on instruction_destruction
    for each row execute function destruction_en_ajout_seul();
create trigger instruction_destruction_sans_troncature before truncate on instruction_destruction
    for each statement execute function destruction_en_ajout_seul();
create trigger journal_effacement_ajout_seul before update or delete on journal_effacement
    for each row execute function destruction_en_ajout_seul();
create trigger journal_effacement_sans_troncature before truncate on journal_effacement
    for each statement execute function destruction_en_ajout_seul();
create trigger journal_effacement_table_ajout_seul before update or delete on journal_effacement_table
    for each row execute function destruction_en_ajout_seul();
create trigger journal_effacement_table_sans_troncature before truncate on journal_effacement_table
    for each statement execute function destruction_en_ajout_seul();

create function destruction_de_fin_de_contrat_en_cours(etablissement_vise varchar) returns boolean
    language plpgsql stable as $$
declare
    annoncee text := current_setting('telesoin.destruction_en_cours', true);
begin
    if etablissement_vise is null or annoncee is null or annoncee !~ '^[0-9a-f-]{36}$' then
        return false;
    end if;
    return exists (select 1 from instruction_destruction i
                   join etablissement e on e.code = i.etablissement
                   where i.identifiant = annoncee::uuid
                     and i.portee = 'ETABLISSEMENT'
                     and i.etablissement = etablissement_vise
                     and e.etat = 'CLOTURE'
                     and not exists (select 1 from journal_effacement j where j.instruction = i.identifiant));
end;
$$;

create or replace function journal_en_ajout_seul() returns trigger language plpgsql as $$
begin
    if tg_op = 'DELETE' then
        if destruction_de_fin_de_contrat_en_cours(old.etablissement) then
            return old;
        end if;
    end if;
    raise exception 'Le journal d''utilisation est en ajout seul : % refusé.', tg_op;
end;
$$;

-- Les tables filles du registre n'ont pas de colonne d'établissement : il se lit sur leur parent,
-- encore présent puisque l'effaceur supprime les tables filles avant leurs parents.
create or replace function registre_securite_en_ajout_seul() returns trigger language plpgsql as $$
declare
    ligne jsonb;
    etablissement_de_la_ligne varchar;
begin
    if tg_op = 'DELETE' then
        ligne := to_jsonb(old);
        etablissement_de_la_ligne := coalesce(ligne ->> 'etablissement',
            (select e.etablissement from evenement_securite e where e.identifiant::text = ligne ->> 'evenement'),
            (select d.etablissement from detection_securite d where d.identifiant::text = ligne ->> 'detection'));
        if destruction_de_fin_de_contrat_en_cours(etablissement_de_la_ligne) then
            return old;
        end if;
    end if;
    raise exception 'Le registre des événements de sécurité est en ajout seul : % refusé sur %.', tg_op, tg_table_name;
end;
$$;
