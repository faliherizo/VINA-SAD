#!/usr/bin/env python3
"""Inventaire du SQL propre à PostgreSQL dans l'API Télésoin (US-609, ADR-0213).

Compte, par fichier et par module, les traits de PostgreSQL que SQL Server et Oracle ne comprennent pas tels quels :
SQL natif des adaptateurs Java, puis migrations Liquibase. Rend des tableaux Markdown sur la sortie standard;
l'inventaire docs/XX977349-261102/analyse/02_architecture/19_inventaire_sql_propre_a_postgresql.md les reprend.

Usage : python3 telesoin/outils/sgbd/inventorier-sql-postgresql.py [racine de telesoin-api]
"""
import collections
import pathlib
import re
import sys

# Traits relevés dans le Java, cherchés sans tenir compte de la casse. Les motifs visent du SQL, pas du Java :
# « :: » suivi d'un type (et non une référence de méthode), « returning » suivi d'une colonne, etc.
TRAITS_JAVA = collections.OrderedDict([
    ("on conflict", r"\bon\s+conflict\b"),
    ("returning", r"\breturning\s+[a-z_*]"),
    ("jsonb / json", r"jsonb|::json\b|->>|\bjson_build|\bjson_agg|\bto_json"),
    ("conversion ::", r"::\s*(text|uuid|int|integer|bigint|date|timestamp|timestamptz|jsonb|json|numeric|boolean"
                      r"|varchar|bytea|regclass|interval|smallint|float|double)\b"),
    ("tableaux", r"=\s*any\s*\(|<>\s*all\s*\(|\barray\s*\[|\bunnest\s*\(|\barray_agg\s*\(|createArrayOf"
                 r"|\btext\[\]|\buuid\[\]"),
    ("ilike", r"\bilike\b"),
    ("skip locked", r"\bskip\s+locked\b"),
    ("limit / offset", r"\blimit\s+(\?|\d|:)|\boffset\s+(\?|\d|:)"),
    ("interval", r"\binterval\s+'|\binterval\s*\("),
    ("now() / horloge", r"\bnow\s*\(\)|\bcurrent_date\b|\bclock_timestamp\b|\blocaltimestamp\b"),
    ("fonctions de date", r"\bdate_trunc\s*\(|\bextract\s*\(\s*(epoch|dow|isodow|year|month|day|hour)|\bto_char\s*\("
                          r"|\bage\s*\(|\bmake_date\s*\("),
    ("agrégats propres", r"\bstring_agg\s*\(|\bbool_or\s*\(|\bbool_and\s*\(|\bfilter\s*\(\s*where\b"
                         r"|\bdistinct\s+on\s*\(|\bpercentile_cont\b"),
    ("séquences / uuid", r"\bnextval\s*\(|\bgen_random_uuid\s*\(|\bcurrval\s*\("),
    ("session / RLS", r"\bset_config\s*\(|\bcurrent_setting\s*\(|\bset\s+role\b|\bset\s+local\b"),
    ("uuid lu en objet", r"getObject\([^)]*UUID\.class\)"),
    ("verrous propres", r"pg_advisory|pg_try_advisory|\block\s+table\b"),
    ("catalogue pg_", r"\bpg_[a-z_]+\s*\(|\bpg_(class|namespace|policy|tables|roles|stat_[a-z_]+)\b"),
    ("booléen littéral", r"(?<![=!<>])(=|<>)\s*(true|false)\b(?!\s*[;,)])|\bis\s+(not\s+)?(true|false)\b"
                         r"|(?<![=!<>])=\s*(true|false)\s*\)\s*(and|or)\b"),
])

TRAITS_LIQUIBASE = collections.OrderedDict([
    ("politiques RLS", r"\bcreate\s+policy\b|\brow\s+level\s+security\b|telesoin_cloisonner\s*\("),
    ("fonctions / plpgsql", r"\bcreate\s+(or\s+replace\s+)?function\b|\blanguage\s+plpgsql\b"),
    ("blocs do $$", r"\bdo\s+\$\$"),
    ("déclencheurs", r"\bcreate\s+(or\s+replace\s+)?(constraint\s+)?trigger\b"),
    ("jsonb", r"\bjsonb\b"),
    ("uuid", r"\buuid\b"),
    ("timestamptz", r"timestamp\s+with\s+time\s+zone|\btimestamptz\b"),
    ("text", r"\btext\b(?!\s*\[)"),
    ("bytea", r"\bbytea\b"),
    ("tableaux", r"\w\[\]|\barray\s*\["),
    ("index gin / partiel", r"\busing\s+gin\b|\bcreate\s+(unique\s+)?index\b[^;]*?\bwhere\b"),
    ("séquences / identité", r"\bcreate\s+sequence\b|\bnextval\s*\(|\bgenerated\s+(always|by\s+default)\s+as\s+identity\b"
                             r"|\bserial\b|\bbigserial\b"),
    ("on conflict", r"\bon\s+conflict\b"),
    ("conversion ::", r"::[a-z]"),
    ("vues", r"\bcreate\s+(or\s+replace\s+)?(materialized\s+)?view\b"),
    ("rôles et droits", r"\bcreate\s+role\b|\bgrant\b|\brevoke\b|\balter\s+default\s+privileges\b"),
    ("extensions", r"\bcreate\s+extension\b"),
    ("comment on", r"\bcomment\s+on\b"),
])

LOURDS = ["politiques RLS", "fonctions / plpgsql", "blocs do $$", "déclencheurs", "jsonb", "tableaux",
          "index gin / partiel", "séquences / identité", "on conflict", "vues", "rôles et droits", "extensions"]

INSTRUCTION_SQL = re.compile(r"\b(select\s+[\w*(]|insert\s+into\s+\w|update\s+\w+\s+set\b|delete\s+from\s+\w"
                             r"|merge\s+into\s+\w)", re.IGNORECASE)
ACCES_JDBC = re.compile(r"JdbcTemplate|JdbcClient|NamedParameterJdbcTemplate|createNativeQuery|nativeQuery\s*=\s*true"
                        r"|PreparedStatement")
IMPORT_CONTEXTE = re.compile(r"import ca\.vinaitsolution\.telesoin\.(?:domain|application)\.([a-z]+)\.")
COMMENTAIRE = re.compile(r"^\s*(//|\*|/\*|@)")


def compter(texte, traits):
    return {nom: len(re.findall(motif, texte, re.IGNORECASE)) for nom, motif in traits.items()}


def sans_commentaires(texte):
    return "\n".join(ligne for ligne in texte.splitlines() if not COMMENTAIRE.match(ligne))


def module_java(chemin, texte):
    """Le module est le paquet d'infrastructure; pour le paquet plat « persistance », le contexte métier importé."""
    parties = list(chemin.parts)
    if "infrastructure" in parties[parties.index("java"):]:
        paquet = parties[len(parties) - 1 - parties[::-1].index("infrastructure") + 1]
    else:
        paquet = "bootstrap"
    if paquet != "persistance":
        return paquet
    contextes = collections.Counter(IMPORT_CONTEXTE.findall(texte))
    return contextes.most_common(1)[0][0] if contextes else "persistance"


def tableau(entetes, lignes):
    sortie = ["| " + " | ".join(entetes) + " |", "|" + "---|" * len(entetes)]
    sortie += ["| " + " | ".join(str(c) for c in ligne) + " |" for ligne in lignes]
    return "\n".join(sortie)


def inventaire_java(racine):
    resultat = []
    for chemin in sorted(racine.glob("telesoin-*/src/main/java/**/*.java")):
        texte = chemin.read_text(encoding="utf-8")
        if not ACCES_JDBC.search(texte):
            continue
        utile = sans_commentaires(texte)
        resultat.append((chemin, module_java(chemin, texte), len(INSTRUCTION_SQL.findall(utile)),
                         compter(utile, TRAITS_JAVA)))
    return resultat


def inventaire_liquibase(racine):
    resultat = []
    for chemin in sorted((racine / "telesoin-bootstrap/src/main/resources/db/changelog").glob("*.sql")):
        texte = chemin.read_text(encoding="utf-8")
        utile = "\n".join(ligne for ligne in texte.splitlines() if not ligne.lstrip().startswith("--"))
        resultat.append((chemin, compter(utile, TRAITS_LIQUIBASE)))
    return resultat


def rendre_java(java):
    noms = list(TRAITS_JAVA)
    total = collections.Counter()
    for _, _, instructions, traits in java:
        total.update(traits)
    print("## Totaux Java\n")
    print(f"Classes à SQL natif : {len(java)}; instructions SQL relevées : {sum(j[2] for j in java)}; "
          f"classes avec au moins un trait : {sum(1 for j in java if sum(j[3].values()))}\n")
    print(tableau(["Trait", "Occurrences", "Fichiers"],
                  [(n, total[n], sum(1 for j in java if j[3][n])) for n in noms]))

    modules = collections.defaultdict(lambda: [0, 0, collections.Counter()])
    for _, module, instructions, traits in java:
        modules[module][0] += 1
        modules[module][1] += instructions
        modules[module][2].update(traits)
    print("\n## Java par module\n")
    lignes = [[m, f, i, sum(t.values())] + [t[n] or "" for n in noms]
              for m, (f, i, t) in sorted(modules.items(), key=lambda e: (-sum(e[1][2].values()), e[0]))]
    print(tableau(["Module", "Classes", "Instr.", "Traits"] + noms, lignes))

    print("\n## Java par fichier (au moins un trait)\n")
    lignes = [[f"`{c.name}`", m, i, sum(t.values()), ", ".join(f"{n} {v}" for n, v in t.items() if v)]
              for c, m, i, t in java if sum(t.values())]
    print(tableau(["Fichier", "Module", "Instr.", "Traits", "Détail"], lignes))


def rendre_liquibase(liquibase):
    total = collections.Counter()
    for _, traits in liquibase:
        total.update(traits)
    print("\n## Totaux Liquibase\n")
    print(f"Fichiers de migration : {len(liquibase)}; fichiers avec au moins un trait lourd : "
          f"{sum(1 for _, t in liquibase if any(t[n] for n in LOURDS))}\n")
    print(tableau(["Trait", "Occurrences", "Fichiers"],
                  [(n, total[n], sum(1 for _, t in liquibase if t[n])) for n in TRAITS_LIQUIBASE]))
    print("\n## Liquibase par fichier (traits lourds seulement)\n")
    lignes = [[f"`{c.name}`"] + [t[n] or "" for n in LOURDS] for c, t in liquibase if any(t[n] for n in LOURDS)]
    print(tableau(["Fichier"] + LOURDS, lignes))


def main():
    racine = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else "telesoin/telesoin-api").resolve()
    rendre_java(inventaire_java(racine))
    rendre_liquibase(inventaire_liquibase(racine))


if __name__ == "__main__":
    main()
