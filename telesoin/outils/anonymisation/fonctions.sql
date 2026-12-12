-- Fonctions de l'anonymisation (Devis 16.12, US-474), temporaires : elles disparaissent avec la session.
\set ON_ERROR_STOP on
select current_database() = :'base' as bonne_base \gset
\if :bonne_base
\else
    \echo 'Anonymisation refusée : TELESOIN_ANONYMISATION_BASE ne nomme pas la base connectée.'
    select 1 / 0 as base_non_nommee;
\endif

begin;
-- Les déclencheurs d'ajout seul sont levés pour la seule durée de la transaction. Sous un super-utilisateur, par
-- session_replication_role. Sans lui (Azure Flexible Server, ADR-0134), le propriétaire du schéma les lève table par
-- table (« disable trigger user », droit du propriétaire), et pg_temp.retablir_les_declencheurs les rétablit avant
-- la validation : la copie n'est jamais validée sans eux.
select rolsuper as super_utilisateur from pg_roles where rolname = current_user \gset
\if :super_utilisateur
set local session_replication_role = replica;
\endif
create temporary table declencheurs_leves (nom_table text primary key) on commit drop;

-- Sel de l'exécution : stable dans la transaction (une valeur, une seule valeur anonyme), oublié à la fin.
create temporary table sel_de_l_anonymisation on commit drop as select md5(random()::text || clock_timestamp()::text) as sel;
create temporary table nam_anonymes (origine text primary key, anonyme text not null) on commit drop;
-- Colonnes déjà traitées : une colonne ne se traite qu'une fois (une seconde passe pseudonymiserait le pseudonyme).
create temporary table colonnes_traitees (nom_table text, nom_colonne text, primary key (nom_table, nom_colonne))
    on commit drop;
-- Clés étrangères levées le temps de pseudonymiser les identifiants de connexion qu'elles relient (ADR-0135), et
-- reposées avant la validation : les reposer revérifie chaque ligne, et une seule référence rompue fait tout échouer.
create temporary table contraintes_levees (nom_table text, nom text, definition text, primary key (nom_table, nom))
    on commit drop;

create function pg_temp.jeton(origine text) returns text language sql stable as $$
    select substr(md5((select sel from sel_de_l_anonymisation) || '|' || origine), 1, 8)
$$;

-- Pseudonyme d'un identifiant de connexion (ADR-0135) : seize signes, pour qu'aucune collision ne heurte l'unicité
-- d'un compte; le sel de l'exécution, oublié à la fin, le rend non réversible et le garde stable dans toute la base.
create function pg_temp.pseudonyme(origine text) returns text language sql stable as $$
    select 'compte-' || substr(md5((select sel from sel_de_l_anonymisation) || '|compte|' || origine), 1, 16)
$$;

-- Code de chaque signe dans le calcul du chiffre de contrôle du NAM (table de NumeroAssuranceMaladie).
create function pg_temp.code_nam(signe char) returns int language sql immutable as $$
    select case when signe between 'A' and 'I' then 193 + ascii(signe) - ascii('A')
                when signe between 'J' and 'R' then 209 + ascii(signe) - ascii('J')
                when signe between 'S' and 'Z' then 226 + ascii(signe) - ascii('S')
                when signe between '0' and '9' then 240 + ascii(signe) - ascii('0')
                else 0 end
$$;

-- NAM fictif : quatre lettres tirées du rang, né le 1er janvier 1950 (« 500101 »), chiffre de jumeau, contrôle.
create function pg_temp.nam_fictif(rang bigint) returns text language plpgsql immutable as $$
declare
    lettres text := '';
    reste bigint := rang / 10;
    poids int[] := array[1, 3, 7, 9];
    total int;
    jumeau char := chr(ascii('0') + (rang % 10)::int);
begin
    for i in 1..4 loop
        lettres := chr(ascii('A') + (reste % 26)::int) || lettres;
        reste := reste / 26;
    end loop;
    total := 0;
    for i in 1..4 loop
        total := total + pg_temp.code_nam(substr(lettres, i, 1)::char) * poids[i];
    end loop;
    -- Année 1950, sexe M, mois 01, jour 01 : poids 1, 7, 1, 3 / 4 / 5, 7 / 6, 9 / 1.
    total := total + pg_temp.code_nam('1') * 1 + pg_temp.code_nam('9') * 7 + pg_temp.code_nam('5') * 1
           + pg_temp.code_nam('0') * 3 + pg_temp.code_nam('M') * 4 + pg_temp.code_nam('0') * 5
           + pg_temp.code_nam('1') * 7 + pg_temp.code_nam('0') * 6 + pg_temp.code_nam('1') * 9
           + pg_temp.code_nam(jumeau) * 1;
    return lettres || '500101' || jumeau || (total % 10)::text;
end
$$;

create function pg_temp.anonymiser(nom_table text, nom_colonne text, traitement text) returns void
    language plpgsql as $$
declare
    expression text;
begin
    if not exists (select from information_schema.columns
                   where table_schema = current_schema() and table_name = nom_table and column_name = nom_colonne) then
        raise exception 'Colonne % . % absente de la base : la liste des champs est à corriger.', nom_table, nom_colonne;
    end if;
    if exists (select from colonnes_traitees t where t.nom_table = anonymiser.nom_table
               and t.nom_colonne = anonymiser.nom_colonne) then
        return;
    end if;
    insert into colonnes_traitees values (nom_table, nom_colonne);
    if traitement = 'identifiant' then
        perform pg_temp.lever_les_cles_etrangeres(nom_table, nom_colonne);
    end if;
    if traitement = 'nam' then
        execute format('insert into nam_anonymes (origine, anonyme) '
                       'select origine, pg_temp.nam_fictif(%s + row_number() over (order by origine)) '
                       'from (select distinct %I::text as origine from %I where %I is not null) valeurs '
                       'where origine not in (select origine from nam_anonymes)',
                       '(select count(*) from nam_anonymes)', nom_colonne, nom_table, nom_colonne);
        expression := format('(select anonyme from nam_anonymes where origine = %I::text)', nom_colonne);
    else
        expression := case traitement
            when 'nom' then format('''Anonyme-'' || pg_temp.jeton(%I::text)', nom_colonne)
            when 'prenom' then format('''Prénom-'' || pg_temp.jeton(%I::text)', nom_colonne)
            when 'date' then format('date_trunc(''year'', %I)', nom_colonne)
            when 'courriel' then format('''anonyme-'' || pg_temp.jeton(%I::text) || ''@exemple.invalid''', nom_colonne)
            when 'telephone' then '''555-0100'''
            -- Un texte vide ne dit rien, et certaines contraintes l'exigent (brouillon de note inscrit) : il reste vide.
            when 'texte' then format('case when %I = '''' then %I else ''Texte anonymisé'' end', nom_colonne,
                                     nom_colonne)
            when 'vide' then 'null'
            when 'initiales' then format('translate(upper(substr(pg_temp.jeton(%I::text), 1, 3)), ''0123456789'', '
                                         '''GHIJKLMNOP'')', nom_colonne)
            -- Un UUID n'est pas un identifiant de connexion : c'est la clé d'une fiche (l'usager titulaire d'un
            -- compte), laissée intacte pour ne rompre aucun lien.
            when 'identifiant' then format('case when %I::text ~* ''^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-'
                                           '[0-9a-f]{4}-[0-9a-f]{12}$'' then %I else pg_temp.pseudonyme(%I::text) end',
                                           nom_colonne, nom_colonne, nom_colonne)
        end;
    end if;
    if current_setting('session_replication_role') <> 'replica'
       and not exists (select from declencheurs_leves where declencheurs_leves.nom_table = anonymiser.nom_table) then
        execute format('alter table %I disable trigger user', nom_table);
        insert into declencheurs_leves values (nom_table);
    end if;
    execute format('update %I set %I = %s where %I is not null', nom_table, nom_colonne, expression, nom_colonne);
end
$$;

-- Toutes les colonnes textuelles dont la table et le nom répondent aux motifs (« * » : n'importe quelle suite), pour
-- les identifiants de connexion que gardent auteurs, décideurs et déclarants (« * *_par identifiant », ADR-0135) :
-- une colonne ajoutée plus tard est traitée sans retoucher la liste. Un motif qui ne désigne rien fait tout échouer.
create function pg_temp.anonymiser_selon(motif_table text, motif_colonne text, traitement text) returns void
    language plpgsql as $$
declare
    colonne record;
    trouvees int := 0;
begin
    for colonne in
        select c.table_name::text as nom_table, c.column_name::text as nom_colonne
        from information_schema.columns c join information_schema.tables t
          on t.table_schema = c.table_schema and t.table_name = c.table_name and t.table_type = 'BASE TABLE'
        where c.table_schema = current_schema() and c.data_type in ('character varying', 'text')
          and c.table_name not like 'databasechangelog%'
          and c.table_name like replace(replace(motif_table, '_', '\_'), '*', '%')
          and c.column_name like replace(replace(motif_colonne, '_', '\_'), '*', '%')
        order by 1, 2
    loop
        perform pg_temp.anonymiser(colonne.nom_table, colonne.nom_colonne, traitement);
        trouvees := trouvees + 1;
    end loop;
    if trouvees = 0 then
        raise exception 'Motif % . % : aucune colonne de la base; la liste des champs est à corriger.', motif_table,
            motif_colonne;
    end if;
end
$$;

-- Lève les clés étrangères qui relient cette colonne (ADR-0135) et pseudonymise de même chaque colonne qui la
-- référence : un identifiant de connexion change partout à la fois, quelle que soit la liste. Les définitions sont
-- gardées pour être reposées avant la validation.
create function pg_temp.lever_les_cles_etrangeres(nom_table text, nom_colonne text) returns void
    language plpgsql as $$
declare
    cle record;
begin
    for cle in
        select c.conname, c.conrelid::regclass::text as enfant, c.confrelid::regclass::text as parent,
               pg_get_constraintdef(c.oid) as definition,
               (select a.attname from pg_attribute a where a.attrelid = c.conrelid and a.attnum = c.conkey[1])::text
                   as colonne_enfant
        from pg_constraint c
        where c.contype = 'f' and c.connamespace = current_schema()::regnamespace
          and ((c.confrelid = nom_table::regclass and exists (select from pg_attribute a where a.attrelid = c.confrelid
                and a.attnum = any (c.confkey) and a.attname = nom_colonne))
            or (c.conrelid = nom_table::regclass and exists (select from pg_attribute a where a.attrelid = c.conrelid
                and a.attnum = any (c.conkey) and a.attname = nom_colonne)))
    loop
        if not exists (select from contraintes_levees l where l.nom_table = cle.enfant and l.nom = cle.conname) then
            insert into contraintes_levees values (cle.enfant, cle.conname, cle.definition);
            execute format('alter table %I drop constraint %I', cle.enfant, cle.conname);
        end if;
        if cle.parent = nom_table then
            perform pg_temp.anonymiser(cle.enfant, cle.colonne_enfant, 'identifiant');
        end if;
    end loop;
end
$$;

-- Repose les clés étrangères levées : PostgreSQL revérifie chaque ligne, et une référence rompue fait tout échouer.
create function pg_temp.reposer_les_cles_etrangeres() returns void language plpgsql as $$
declare
    levee record;
begin
    for levee in select nom_table, nom, definition from contraintes_levees loop
        execute format('alter table %I add constraint %I %s', levee.nom_table, levee.nom, levee.definition);
    end loop;
end
$$;

-- Rétablit les déclencheurs levés table par table, dans la transaction même, avant sa validation.
create function pg_temp.retablir_les_declencheurs() returns void language plpgsql as $$
declare
    levee record;
begin
    for levee in select nom_table from declencheurs_leves loop
        execute format('alter table %I enable trigger user', levee.nom_table);
    end loop;
end
$$;

-- Garde-fous : aucune valeur d'origine d'un NAM ne subsiste dans la colonne anonymisée; si les identifiants de
-- connexion sont traités, aucun compte du personnel n'en garde un d'origine (ADR-0135).
create function pg_temp.verifier_l_anonymisation() returns void language plpgsql as $$
begin
    if exists (select from nam_anonymes where origine = anonyme) then
        raise exception 'Un NAM d''origine subsiste : anonymisation annulée.';
    end if;
    if exists (select from colonnes_traitees where nom_table = 'compte_utilisateur' and nom_colonne = 'identifiant')
       and exists (select from compte_utilisateur where identifiant not like 'compte-%'
                   and identifiant !~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$') then
        raise exception 'Un identifiant de connexion d''origine subsiste : anonymisation annulée.';
    end if;
end
$$;
