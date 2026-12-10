package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleBinaryOperator;
import java.util.regex.Pattern;

/**
 * Les fonctions du langage — une liste fermée, que rien ne permet d'étendre depuis une expression.
 *
 * <p>Chacune est totale : elle rend une valeur pour toute entrée, au besoin « inconnu ». Aucune ne
 * lit l'horloge (la date du jour est fournie par l'environnement), aucune ne touche au réseau ni au
 * stockage. C'est ce qui rend l'évaluation déterministe, donc identique au serveur et au navigateur.
 */
public final class Fonctions {

    /** Nombre maximal d'arguments d'un appel, quel que soit la fonction. */
    static final int ARGUMENTS_MAXIMUM = 50;

    private static final int SANS_LIMITE = ARGUMENTS_MAXIMUM;
    private static final double[] PUISSANCES_DE_DIX = {1, 10, 100, 1e3, 1e4, 1e5, 1e6};
    private static final double SANS_ARRONDI = 1e15;
    private static final Pattern NUMERIQUE = Pattern.compile("-?[0-9]+([.,][0-9]+)?");
    private static final Pattern DATE = Pattern.compile("[0-9]{4}-[0-9]{2}-[0-9]{2}");

    /** Arité admise de chaque fonction : minimum et maximum. */
    private static final Map<String, int[]> ARITES = Map.ofEntries(
            Map.entry("vide", new int[] {1, 1}),
            Map.entry("contient", new int[] {2, 2}),
            Map.entry("somme", new int[] {1, SANS_LIMITE}),
            Map.entry("min", new int[] {1, SANS_LIMITE}),
            Map.entry("max", new int[] {1, SANS_LIMITE}),
            Map.entry("nombre", new int[] {1, SANS_LIMITE}),
            Map.entry("arrondi", new int[] {2, 2}),
            Map.entry("abs", new int[] {1, 1}),
            Map.entry("si", new int[] {3, 3}),
            Map.entry("jours", new int[] {2, 2}),
            Map.entry("annees", new int[] {2, 2}),
            Map.entry("aujourdhui", new int[] {0, 0}),
            Map.entry("date", new int[] {1, 1}),
            Map.entry("numerique", new int[] {1, 1}));

    private Fonctions() {
    }

    /** Les noms des fonctions — ce que les vecteurs de conformité doivent tous éprouver. */
    static java.util.Set<String> noms() {
        return ARITES.keySet();
    }

    static boolean existe(String nom) {
        return ARITES.containsKey(nom);
    }

    /** Refuse un appel dont le nombre d'arguments ne convient pas à la fonction, à la position de l'appel. */
    static void verifierLArite(String nom, int arguments, int position) {
        int[] arite = ARITES.get(nom);
        if (arguments >= arite[0] && arguments <= arite[1]) {
            return;
        }
        if (arite[0] == arite[1]) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.nombre-d-arguments",
                    "« {{fonction}} » attend {{arite}} argument(s).",
                    position, ParametreDeRefus.texte("fonction", nom), ParametreDeRefus.nombre("arite", arite[0]));
        }
        throw new ExpressionInvalide("refus.domaine.questionnaire.expression.nombre-d-arguments-borne",
                "« {{fonction}} » attend de {{minimum}} à {{maximum}} arguments.", position,
                ParametreDeRefus.texte("fonction", nom), ParametreDeRefus.nombre("minimum", arite[0]),
                ParametreDeRefus.nombre("maximum", arite[1]));
    }

    static Valeur appliquer(String nom, List<Valeur> arguments, long aujourdhui) {
        return switch (nom) {
            case "vide" -> vide(arguments.get(0));
            case "contient" -> contient(arguments.get(0), arguments.get(1));
            case "somme" -> agreger(arguments, Double::sum);
            case "min" -> agreger(arguments, Math::min);
            case "max" -> agreger(arguments, Math::max);
            case "nombre" -> Valeur.nombre(aplatir(arguments).stream().filter(v -> !(v instanceof Valeur.Nulle)).count());
            case "arrondi" -> arrondi(arguments.get(0), arguments.get(1));
            case "abs" -> arguments.get(0) instanceof Valeur.Nombre x ? Valeur.nombre(Math.abs(x.valeur())) : Valeur.NUL;
            case "si" -> si(arguments.get(0), arguments.get(1), arguments.get(2));
            case "jours" -> jours(arguments.get(0), arguments.get(1));
            case "annees" -> annees(arguments.get(0), arguments.get(1));
            case "aujourdhui" -> new Valeur.Jour(aujourdhui);
            case "date" -> arguments.get(0) instanceof Valeur.Texte texte ? jour(texte.valeur()) : Valeur.NUL;
            default -> numerique(arguments.get(0));
        };
    }

    /** Lit un jour civil « AAAA-MM-JJ »; tout le reste est inconnu. */
    public static Valeur jour(String texte) {
        if (texte == null || !DATE.matcher(texte).matches()) {
            return Valeur.NUL;
        }
        try {
            return new Valeur.Jour(LocalDate.parse(texte).toEpochDay());
        } catch (DateTimeException invalide) {
            return Valeur.NUL;
        }
    }

    /** Lit un nombre saisi : chiffres, signe moins, virgule ou point décimal. */
    public static Valeur nombreSaisi(String texte) {
        if (texte == null || !NUMERIQUE.matcher(texte).matches()) {
            return Valeur.NUL;
        }
        return Valeur.nombre(Double.parseDouble(texte.replace(',', '.')));
    }

    private static Valeur vide(Valeur valeur) {
        return Valeur.booleen(switch (valeur) {
            case Valeur.Nulle nulle -> true;
            case Valeur.Texte texte -> texte.valeur().isEmpty();
            case Valeur.Liste liste -> liste.elements().stream().allMatch(v -> v instanceof Valeur.Nulle);
            default -> false;
        });
    }

    private static Valeur contient(Valeur ensemble, Valeur cherche) {
        if (cherche instanceof Valeur.Nulle) {
            return Valeur.NUL;
        }
        return switch (ensemble) {
            case Valeur.Nulle nulle -> Valeur.FAUX;
            case Valeur.Liste liste ->
                    Valeur.booleen(liste.elements().stream().anyMatch(element -> Evaluateur.egales(element, cherche)));
            case Valeur.Texte texte -> Valeur.booleen(Evaluateur.egales(texte, cherche));
            default -> Valeur.NUL;
        };
    }

    /**
     * Somme, minimum ou maximum des nombres connus. Les inconnus sont ignorés — c'est le sens d'un
     * score partiel —, mais un texte au milieu de nombres rend l'agrégat inconnu plutôt que faux.
     */
    private static Valeur agreger(List<Valeur> arguments, DoubleBinaryOperator operation) {
        Double resultat = null;
        for (Valeur valeur : aplatir(arguments)) {
            if (valeur instanceof Valeur.Nulle) {
                continue;
            }
            if (!(valeur instanceof Valeur.Nombre nombre)) {
                return Valeur.NUL;
            }
            resultat = resultat == null ? nombre.valeur() : operation.applyAsDouble(resultat, nombre.valeur());
        }
        return resultat == null ? Valeur.NUL : Valeur.nombre(resultat);
    }

    private static List<Valeur> aplatir(List<Valeur> arguments) {
        List<Valeur> plates = new ArrayList<>();
        for (Valeur argument : arguments) {
            if (argument instanceof Valeur.Liste liste) {
                plates.addAll(liste.elements());
            } else {
                plates.add(argument);
            }
        }
        return plates;
    }

    private static Valeur arrondi(Valeur valeur, Valeur decimales) {
        if (!(valeur instanceof Valeur.Nombre nombre) || !(decimales instanceof Valeur.Nombre rang)) {
            return Valeur.NUL;
        }
        double n = rang.valeur();
        if (n != Math.rint(n) || n < 0 || n >= PUISSANCES_DE_DIX.length) {
            return Valeur.NUL;
        }
        double facteur = PUISSANCES_DE_DIX[(int) n];
        double produit = nombre.valeur() * facteur;
        if (Math.abs(produit) >= SANS_ARRONDI) {
            return nombre;
        }
        return Valeur.nombre(Math.round(produit) / facteur);
    }

    private static Valeur si(Valeur condition, Valeur alors, Valeur sinon) {
        if (condition instanceof Valeur.Booleen booleen) {
            return booleen.valeur() ? alors : sinon;
        }
        return Valeur.NUL;
    }

    private static Valeur jours(Valeur debut, Valeur fin) {
        if (debut instanceof Valeur.Jour de && fin instanceof Valeur.Jour a) {
            return Valeur.nombre(a.jourEpoque() - de.jourEpoque());
        }
        return Valeur.NUL;
    }

    /** Années révolues entre deux jours : l'âge, quand le premier est une date de naissance. */
    private static Valeur annees(Valeur debut, Valeur fin) {
        if (!(debut instanceof Valeur.Jour premier) || !(fin instanceof Valeur.Jour second)) {
            return Valeur.NUL;
        }
        long de = premier.jourEpoque();
        long a = second.jourEpoque();
        return Valeur.nombre(a < de ? -anneesRevolues(a, de) : anneesRevolues(de, a));
    }

    private static int anneesRevolues(long de, long a) {
        LocalDate depart = LocalDate.ofEpochDay(de);
        LocalDate arrivee = LocalDate.ofEpochDay(a);
        int annees = arrivee.getYear() - depart.getYear();
        boolean avantLAnniversaire = arrivee.getMonthValue() < depart.getMonthValue()
                || (arrivee.getMonthValue() == depart.getMonthValue()
                && arrivee.getDayOfMonth() < depart.getDayOfMonth());
        return avantLAnniversaire ? annees - 1 : annees;
    }

    private static Valeur numerique(Valeur valeur) {
        return switch (valeur) {
            case Valeur.Nombre nombre -> nombre;
            case Valeur.Texte texte -> nombreSaisi(texte.valeur().trim());
            default -> Valeur.NUL;
        };
    }
}
