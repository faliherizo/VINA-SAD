package ca.vinaitsolution.telesoin.persistance;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Réécrit une condition de PostgreSQL, déjà débarrassée de ses conversions, dans la logique de T-SQL (US-609-g,
 * ADR-0228). PostgreSQL traite un prédicat comme une valeur : {@code (a is null) = (b is null)}, une colonne booléenne
 * nue ({@code en_cours or …}), {@code not acceptee}. T-SQL n'a ni valeur booléenne ni colonne prédicat : une colonne
 * {@code bit} se compare à 1, et l'égalité de deux prédicats devient « tous deux vrais, ou tous deux faux » — ce qui
 * revient au même ici, aucun des prédicats comparés ne pouvant être inconnu ({@code is null}, colonnes obligatoires).
 */
final class ExpressionBooleenne {

    private static final Pattern JETON = Pattern.compile(
            "\\s*('(?:[^']|'')*'|<>|<=|>=|!=|[()=<>,+*/-]|\\d+(?:\\.\\d+)?|[A-Za-z_][A-Za-z_0-9]*)");
    private static final Set<String> COMPARAISONS = Set.of("=", "<>", "!=", "<", ">", "<=", ">=");
    private static final Set<String> OPERATEURS = Set.of("+", "-", "*", "/");

    private final List<String> jetons;
    private final Set<String> booleens;
    private int position;

    private ExpressionBooleenne(List<String> jetons, Set<String> booleens) {
        this.jetons = jetons;
        this.booleens = booleens;
    }

    /** Noeud de l'arbre : son texte T-SQL, et s'il est un prédicat (vrai ou faux) plutôt qu'une valeur. */
    private record Noeud(String sql, boolean predicat, boolean colonneBooleenne) {

        String commePredicat() {
            return colonneBooleenne ? sql + " = 1" : sql;
        }

        boolean booleen() {
            return predicat || colonneBooleenne;
        }
    }

    static String traduire(String expression, Set<String> colonnesBooleennes) {
        List<String> jetons = new ArrayList<>();
        Matcher m = JETON.matcher(expression);
        int fin = 0;
        while (m.find() && m.start() == fin) {
            jetons.add(m.group(1));
            fin = m.end();
        }
        if (!expression.substring(fin).isBlank()) {
            throw new IllegalArgumentException("Condition non lue à partir de « " + expression.substring(fin)
                    + " » : " + expression);
        }
        ExpressionBooleenne lecteur = new ExpressionBooleenne(jetons, colonnesBooleennes);
        Noeud racine = lecteur.ou();
        if (lecteur.position != jetons.size()) {
            throw new IllegalArgumentException("Condition non lue jusqu'au bout : " + expression);
        }
        return racine.commePredicat();
    }

    private Noeud ou() {
        Noeud gauche = et();
        while (estMot("or")) {
            position++;
            gauche = new Noeud(gauche.commePredicat() + " or " + et().commePredicat(), true, false);
        }
        return gauche;
    }

    private Noeud et() {
        Noeud gauche = non();
        while (estMot("and")) {
            position++;
            gauche = new Noeud(gauche.commePredicat() + " and " + non().commePredicat(), true, false);
        }
        return gauche;
    }

    private Noeud non() {
        if (estMot("not")) {
            position++;
            Noeud nie = non();
            return nie.colonneBooleenne() ? new Noeud(nie.sql() + " = 0", true, false)
                    : new Noeud("not " + nie.sql(), true, false);
        }
        return comparaison();
    }

    private Noeud comparaison() {
        Noeud gauche = somme();
        if (position < jetons.size() && COMPARAISONS.contains(jetons.get(position))) {
            String operateur = jetons.get(position++);
            Noeud droite = somme();
            if (gauche.booleen() && droite.booleen()) {
                String p = gauche.commePredicat();
                String q = droite.commePredicat();
                String egaux = "((" + p + " and " + q + ") or (not (" + p + ") and not (" + q + ")))";
                if (operateur.equals("=")) {
                    return new Noeud(egaux, true, false);
                }
                if (operateur.equals("<>") || operateur.equals("!=")) {
                    return new Noeud("not " + egaux, true, false);
                }
                throw new IllegalArgumentException("Comparaison d'ordre entre prédicats : " + operateur);
            }
            return new Noeud(gauche.sql() + " " + (operateur.equals("!=") ? "<>" : operateur) + " " + droite.sql(),
                    true, false);
        }
        if (estMot("is")) {
            position++;
            boolean negation = estMot("not");
            if (negation) {
                position++;
            }
            attendre("null");
            return new Noeud(gauche.sql() + (negation ? " is not null" : " is null"), true, false);
        }
        boolean negation = estMot("not") && position + 1 < jetons.size()
                && (jetons.get(position + 1).equalsIgnoreCase("in")
                || jetons.get(position + 1).equalsIgnoreCase("like"));
        if (negation) {
            position++;
        }
        if (estMot("in")) {
            position++;
            attendre("(");
            List<String> valeurs = new ArrayList<>();
            valeurs.add(somme().sql());
            while (estMot(",")) {
                position++;
                valeurs.add(somme().sql());
            }
            attendre(")");
            return new Noeud(gauche.sql() + (negation ? " not in (" : " in (") + String.join(", ", valeurs) + ")",
                    true, false);
        }
        if (estMot("like")) {
            position++;
            return new Noeud(gauche.sql() + (negation ? " not like " : " like ") + somme().sql(), true, false);
        }
        return gauche;
    }

    private Noeud somme() {
        Noeud gauche = terme();
        while (position < jetons.size() && OPERATEURS.contains(jetons.get(position))) {
            String operateur = jetons.get(position++);
            gauche = new Noeud(gauche.sql() + " " + operateur + " " + terme().sql(), false, false);
        }
        return gauche;
    }

    private Noeud terme() {
        String jeton = jetons.get(position++);
        if (jeton.equals("(")) {
            Noeud interieur = ou();
            attendre(")");
            return new Noeud("(" + interieur.sql() + ")", interieur.predicat(), interieur.colonneBooleenne());
        }
        if (jeton.equals("-")) {
            return new Noeud("-" + terme().sql(), false, false);
        }
        if (jeton.equalsIgnoreCase("true") || jeton.equalsIgnoreCase("false")) {
            return new Noeud(jeton.equalsIgnoreCase("true") ? "1" : "0", false, false);
        }
        if (estMot("(") && Character.isLetter(jeton.charAt(0))) {
            position++;
            List<String> arguments = new ArrayList<>();
            if (!estMot(")")) {
                arguments.add(ou().sql());
                while (estMot(",")) {
                    position++;
                    arguments.add(ou().sql());
                }
            }
            attendre(")");
            if (jeton.equalsIgnoreCase("mod") && arguments.size() == 2) {
                return new Noeud("(" + arguments.get(0) + " % " + arguments.get(1) + ")", false, false);
            }
            return new Noeud(jeton.toLowerCase(Locale.ROOT) + "(" + String.join(", ", arguments) + ")", false, false);
        }
        if (Character.isLetter(jeton.charAt(0)) || jeton.charAt(0) == '_') {
            return new Noeud(TraductionVersSqlServer.identifiant(jeton), false,
                    booleens.contains(jeton.toLowerCase(Locale.ROOT)));
        }
        return new Noeud(jeton, false, false);
    }

    private boolean estMot(String mot) {
        return position < jetons.size() && jetons.get(position).equalsIgnoreCase(mot);
    }

    private void attendre(String attendu) {
        if (!estMot(attendu)) {
            throw new IllegalArgumentException("« " + attendu + " » attendu en position " + position + " : " + jetons);
        }
        position++;
    }
}
