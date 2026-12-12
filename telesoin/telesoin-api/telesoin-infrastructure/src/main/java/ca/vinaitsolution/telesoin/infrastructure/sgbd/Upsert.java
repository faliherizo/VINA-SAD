package ca.vinaitsolution.telesoin.infrastructure.sgbd;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Une insertion qui tient compte d'une ligne déjà présente : « upsert » (US-609-e, ADR-0226). L'adaptateur décrit
 * l'écriture une fois — table, colonnes et leurs paramètres, clé du conflit, geste sur conflit — et chaque dialecte la
 * rédige dans la langue de son SGBD ({@link DialecteSql#upsert}) : {@code insert … on conflict} sur PostgreSQL,
 * {@code merge … with (updlock, holdlock)} sur SQL Server. L'adaptateur ne porte donc plus deux textes par instruction.
 *
 * <p>La description ne connaît pas le type des colonnes, et n'a pas à le connaître : sur SQL Server, le dialecte
 * convertit chaque valeur de clé au type de sa colonne dans le texte même, pour que l'écriture cherche la clé par une
 * recherche ponctuelle au lieu de parcourir l'index — un parcours sous verrous de plage interbloquait deux écritures
 * simultanées de la même clé (erreur 1205, ADR-0246). Chaque paramètre reste écrit une seule fois : les appelants lient
 * leurs paramètres comme avant.
 *
 * <p>La description n'admet que des noms (table, colonnes, contrainte) et des paramètres liés ({@code ?},
 * {@code :nom}) ou des entiers écrits dans le code : aucune valeur reçue ne peut se glisser dans le texte SQL par ce
 * chemin. La signature rend l'invalide impossible : un conflit « sur n'importe quelle clé » ne peut que s'ignorer,
 * comme PostgreSQL l'exige ({@code on conflict do nothing} sans cible), et chaque clé nommée doit être une colonne
 * insérée, faute de quoi SQL Server n'aurait rien à comparer.
 */
public final class Upsert {

    private static final Pattern NOM = Pattern.compile("[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern TABLE = Pattern.compile("([A-Za-z_][A-Za-z0-9_]*\\.)?[A-Za-z_][A-Za-z0-9_]*");
    private static final Pattern VALEUR = Pattern.compile("\\?|:[A-Za-z][A-Za-z0-9_]*|-?[0-9]{1,9}");

    /** Ce que PostgreSQL écrit après {@code on conflict} : les colonnes de la clé, une contrainte nommée, ou rien. */
    enum Cible { COLONNES, CONTRAINTE, AUCUNE }

    /** Une colonne réécrite sur conflit : par la valeur proposée, ou par sa propre valeur plus un. */
    record Affectation(String colonne, boolean incrementee) {
    }

    private final Insertion insertion;
    private final Cible cible;
    private final String contrainte;
    private final List<List<String>> cles;
    private final List<Affectation> affectations;
    private final String renvoyee;

    private Upsert(Conflit conflit, List<Affectation> affectations, String renvoyee) {
        this.insertion = conflit.insertion;
        this.cible = conflit.cible;
        this.contrainte = conflit.contrainte;
        this.cles = conflit.cles;
        this.affectations = List.copyOf(affectations);
        this.renvoyee = renvoyee;
    }

    /** Commence la description d'une insertion dans cette table ({@code schema.table} admis). */
    public static Insertion dans(String table) {
        return new Insertion(exiger(table, TABLE, "table"), List.of(), List.of());
    }

    /** La même écriture, qui rend en plus cette colonne de la ligne insérée ou mise à jour (aucune ligne sinon). */
    public Upsert renvoyer(String colonne) {
        if (renvoyee != null) {
            throw new IllegalStateException("L'upsert de " + insertion.table + " renvoie déjà " + renvoyee + ".");
        }
        return new Upsert(new Conflit(insertion, cible, contrainte, cles), affectations, exiger(colonne, NOM, "colonne"));
    }

    String table() {
        return insertion.table;
    }

    List<String> colonnes() {
        return insertion.colonnes;
    }

    List<String> valeurs() {
        return insertion.valeurs;
    }

    Cible cible() {
        return cible;
    }

    String contrainte() {
        return contrainte;
    }

    List<List<String>> cles() {
        return cles;
    }

    List<Affectation> affectations() {
        return affectations;
    }

    Optional<String> renvoyee() {
        return Optional.ofNullable(renvoyee);
    }

    /** Les colonnes insérées, chacune avec son paramètre lié. */
    public static final class Insertion {

        private final String table;
        private final List<String> colonnes;
        private final List<String> valeurs;

        private Insertion(String table, List<String> colonnes, List<String> valeurs) {
            this.table = table;
            this.colonnes = colonnes;
            this.valeurs = valeurs;
        }

        /**
         * Une colonne de plus, et ce qu'elle reçoit.
         *
         * @param valeur paramètre lié ({@code ?} ou {@code :nom}) ou entier écrit dans le code, jamais une valeur reçue
         */
        public Insertion colonne(String nom, String valeur) {
            String colonne = exiger(nom, NOM, "colonne");
            if (colonnes.contains(colonne)) {
                throw new IllegalArgumentException("Colonne « " + colonne + " » insérée deux fois dans " + table + ".");
            }
            List<String> plusDeColonnes = new ArrayList<>(colonnes);
            plusDeColonnes.add(colonne);
            List<String> plusDeValeurs = new ArrayList<>(valeurs);
            plusDeValeurs.add(exiger(valeur, VALEUR, "valeur"));
            return new Insertion(table, List.copyOf(plusDeColonnes), List.copyOf(plusDeValeurs));
        }

        /** Le conflit sur cette clé unique : PostgreSQL la nomme ({@code on conflict (…)}), SQL Server la compare. */
        public Conflit surLaCle(String... colonnesDeLaCle) {
            return new Conflit(exigerDesColonnes(), Cible.COLONNES, null, List.of(cle(colonnesDeLaCle)));
        }

        /**
         * Le conflit sur cette contrainte d'unicité : PostgreSQL la nomme ({@code on conflict on constraint …}), SQL
         * Server compare ses colonnes.
         */
        public Conflit surLaContrainte(String nom, String... colonnesDeLaContrainte) {
            return new Conflit(exigerDesColonnes(), Cible.CONTRAINTE, exiger(nom, NOM, "contrainte"),
                    List.of(cle(colonnesDeLaContrainte)));
        }

        /**
         * Le conflit sur n'importe laquelle des clés uniques de la table ({@code on conflict do nothing} sans cible).
         * SQL Server n'a pas d'équivalent sans cible : chaque clé unique de la table doit donc être énumérée — la
         * clé primaire comme les autres —, pour qu'une ligne présente par l'une d'elles soit ignorée sur les deux SGBD.
         */
        @SafeVarargs
        public final ConflitSurUneCle surChaqueCle(List<String>... clesUniques) {
            Insertion insertion = exigerDesColonnes();
            if (clesUniques.length == 0) {
                throw new IllegalArgumentException("Aucune clé unique nommée pour " + table + ".");
            }
            List<List<String>> toutes = new ArrayList<>();
            for (List<String> cleUnique : clesUniques) {
                toutes.add(cle(cleUnique.toArray(String[]::new)));
            }
            return new ConflitSurUneCle(new Conflit(insertion, Cible.AUCUNE, null, List.copyOf(toutes)));
        }

        private Insertion exigerDesColonnes() {
            if (colonnes.isEmpty()) {
                throw new IllegalStateException("Aucune colonne insérée dans " + table + ".");
            }
            return this;
        }

        private List<String> cle(String... colonnesDeLaCle) {
            if (colonnesDeLaCle.length == 0) {
                throw new IllegalArgumentException("Clé vide pour " + table + ".");
            }
            Set<String> vues = new LinkedHashSet<>();
            for (String colonne : colonnesDeLaCle) {
                if (!colonnes.contains(colonne)) {
                    throw new IllegalArgumentException("La clé de " + table + " nomme « " + colonne
                            + " », qui n'est pas insérée : SQL Server ne pourrait pas la comparer.");
                }
                vues.add(colonne);
            }
            return List.copyOf(vues);
        }
    }

    /** Une clé de conflit nommée : la ligne présente s'ignore ou se met à jour. */
    public static final class Conflit {

        private final Insertion insertion;
        private final Cible cible;
        private final String contrainte;
        private final List<List<String>> cles;

        private Conflit(Insertion insertion, Cible cible, String contrainte, List<List<String>> cles) {
            this.insertion = insertion;
            this.cible = cible;
            this.contrainte = contrainte;
            this.cles = cles;
        }

        /** La ligne présente fait foi : l'insertion n'écrit rien, et compte zéro ligne. */
        public Upsert neRienFaire() {
            return new Upsert(this, List.of(), null);
        }

        /** La ligne présente prend les valeurs proposées pour ces colonnes, insérées et hors de la clé. */
        public Upsert remplacer(String... colonnes) {
            if (colonnes.length == 0) {
                throw new IllegalArgumentException("Aucune colonne à remplacer dans " + insertion.table + ".");
            }
            Set<String> cle = new HashSet<>(cles.getFirst());
            List<Affectation> affectations = new ArrayList<>();
            for (String colonne : colonnes) {
                if (!insertion.colonnes.contains(colonne) || cle.contains(colonne)) {
                    throw new IllegalArgumentException("« " + colonne + " » n'est pas une colonne insérée hors de la "
                            + "clé de " + insertion.table + ".");
                }
                affectations.add(new Affectation(colonne, false));
            }
            return new Upsert(this, affectations, null);
        }

        /** La ligne présente ajoute un à cette colonne (compteur), sous le verrou que pose l'écriture. */
        public Upsert incrementer(String colonne) {
            return new Upsert(this, List.of(new Affectation(exiger(colonne, NOM, "colonne"), true)), null);
        }
    }

    /** Un conflit sur l'une quelconque des clés : la ligne présente fait foi, rien d'autre n'est permis. */
    public static final class ConflitSurUneCle {

        private final Conflit conflit;

        private ConflitSurUneCle(Conflit conflit) {
            this.conflit = conflit;
        }

        /** La ligne présente fait foi : l'insertion n'écrit rien, et compte zéro ligne. */
        public Upsert neRienFaire() {
            return conflit.neRienFaire();
        }
    }

    private static String exiger(String texte, Pattern forme, String quoi) {
        if (texte == null || !forme.matcher(texte).matches()) {
            throw new IllegalArgumentException("Upsert : " + quoi + " refusé(e) « " + texte
                    + " » (nom SQL, paramètre lié ou entier attendu).");
        }
        return texte;
    }
}
