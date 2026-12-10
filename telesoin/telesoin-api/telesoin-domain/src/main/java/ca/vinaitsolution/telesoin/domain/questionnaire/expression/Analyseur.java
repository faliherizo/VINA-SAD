package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Analyse descendante de la grammaire du langage (ADR-0032) :
 *
 * <pre>
 * expression     := ou
 * ou             := et ( "ou" et )*
 * et             := non ( "et" non )*
 * non            := "non" non | comparaison
 * comparaison    := addition ( ("=" | "!=" | "&lt;" | "&lt;=" | "&gt;" | "&gt;=") addition )?
 * addition       := produit ( ("+" | "-") produit )*
 * produit        := unaire ( ("*" | "/") unaire )*
 * unaire         := "-" unaire | primaire
 * primaire       := NOMBRE | TEXTE | "vrai" | "faux" | FONCTION "(" arguments? ")" | NOM | "(" expression ")"
 * </pre>
 *
 * <p>La profondeur d'imbrication est bornée : une expression pathologique (mille parenthèses) est
 * refusée à l'enregistrement plutôt que de faire déborder la pile au moment de l'évaluer.
 */
final class Analyseur {

    static final int PROFONDEUR_MAXIMALE = 20;

    private static final Set<String> COMPARAISONS = Set.of("=", "!=", "<", "<=", ">", ">=");
    private static final Set<String> MOTS_RESERVES = Set.of("et", "ou", "non", "vrai", "faux");

    private final List<Lexeur.Lexeme> lexemes;
    private int rang;
    private int profondeur;

    private Analyseur(List<Lexeur.Lexeme> lexemes) {
        this.lexemes = lexemes;
    }

    static Noeud analyser(String source) {
        Analyseur analyseur = new Analyseur(Lexeur.decouper(source));
        Noeud racine = analyseur.ou();
        Lexeur.Lexeme reste = analyseur.courant();
        if (!reste.nature().equals(Lexeur.FIN)) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.element-inattendu",
                    "élément inattendu « {{element}} ».",
                    reste.position(), ParametreDeRefus.texte("element", reste.texte()));
        }
        return racine;
    }

    private Noeud ou() {
        Noeud gauche = et();
        while (courant().est(Lexeur.NOM, "ou")) {
            int position = avancer().position();
            gauche = new Noeud.Binaire("ou", gauche, et(), position);
        }
        return gauche;
    }

    private Noeud et() {
        Noeud gauche = non();
        while (courant().est(Lexeur.NOM, "et")) {
            int position = avancer().position();
            gauche = new Noeud.Binaire("et", gauche, non(), position);
        }
        return gauche;
    }

    private Noeud non() {
        if (!courant().est(Lexeur.NOM, "non")) {
            return comparaison();
        }
        int position = avancer().position();
        entrer(position);
        Noeud operande = non();
        profondeur--;
        return new Noeud.Unaire("non", operande, position);
    }

    private Noeud comparaison() {
        Noeud gauche = addition();
        if (!estComparaison(courant())) {
            return gauche;
        }
        Lexeur.Lexeme operateur = avancer();
        Noeud comparee = new Noeud.Binaire(operateur.texte(), gauche, addition(), operateur.position());
        if (estComparaison(courant())) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.comparaisons-enchainees",
                    "deux comparaisons s'enchaînent : reliez-les par « et ».", courant().position());
        }
        return comparee;
    }

    private Noeud addition() {
        Noeud gauche = produit();
        while (courant().est(Lexeur.OPERATEUR, "+") || courant().est(Lexeur.OPERATEUR, "-")) {
            Lexeur.Lexeme operateur = avancer();
            gauche = new Noeud.Binaire(operateur.texte(), gauche, produit(), operateur.position());
        }
        return gauche;
    }

    private Noeud produit() {
        Noeud gauche = unaire();
        while (courant().est(Lexeur.OPERATEUR, "*") || courant().est(Lexeur.OPERATEUR, "/")) {
            Lexeur.Lexeme operateur = avancer();
            gauche = new Noeud.Binaire(operateur.texte(), gauche, unaire(), operateur.position());
        }
        return gauche;
    }

    private Noeud unaire() {
        if (!courant().est(Lexeur.OPERATEUR, "-")) {
            return primaire();
        }
        int position = avancer().position();
        entrer(position);
        Noeud operande = unaire();
        profondeur--;
        return new Noeud.Unaire("-", operande, position);
    }

    private Noeud primaire() {
        Lexeur.Lexeme lexeme = courant();
        return switch (lexeme.nature()) {
            case Lexeur.NOMBRE -> {
                avancer();
                yield new Noeud.Litteral(Valeur.nombre(Double.parseDouble(lexeme.texte())), lexeme.position());
            }
            case Lexeur.TEXTE -> {
                avancer();
                yield new Noeud.Litteral(new Valeur.Texte(lexeme.texte()), lexeme.position());
            }
            case Lexeur.NOM -> nom(lexeme);
            case Lexeur.FIN -> throw new ExpressionInvalide("refus.domaine.questionnaire.expression.incomplete",
                    "l'expression est incomplète.",
                    lexeme.position());
            default -> parenthese(lexeme);
        };
    }

    private Noeud nom(Lexeur.Lexeme lexeme) {
        String nom = lexeme.texte();
        if (nom.equals("vrai") || nom.equals("faux")) {
            avancer();
            return new Noeud.Litteral(Valeur.booleen(nom.equals("vrai")), lexeme.position());
        }
        if (MOTS_RESERVES.contains(nom)) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.mot-mal-place",
                    "le mot « {{mot}} » est mal placé.",
                    lexeme.position(), ParametreDeRefus.texte("mot", nom));
        }
        avancer();
        if (!courant().est(Lexeur.OPERATEUR, "(")) {
            return new Noeud.Reference(nom, lexeme.position());
        }
        if (!Fonctions.existe(nom)) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.fonction-inconnue",
                    "la fonction « {{fonction}} » n'existe pas.",
                    lexeme.position(), ParametreDeRefus.texte("fonction", nom));
        }
        avancer();
        entrer(lexeme.position());
        List<Noeud> arguments = new ArrayList<>();
        if (!courant().est(Lexeur.OPERATEUR, ")")) {
            arguments.add(ou());
            while (courant().est(Lexeur.OPERATEUR, ",")) {
                avancer();
                arguments.add(ou());
            }
        }
        exigerFermeture();
        profondeur--;
        if (arguments.size() > Fonctions.ARGUMENTS_MAXIMUM) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.trop-d-arguments",
                    "un appel compte au plus {{maximum}} arguments.",
                    lexeme.position(), ParametreDeRefus.nombre("maximum", Fonctions.ARGUMENTS_MAXIMUM));
        }
        Fonctions.verifierLArite(nom, arguments.size(), lexeme.position());
        return new Noeud.Appel(nom, arguments, lexeme.position());
    }

    private Noeud parenthese(Lexeur.Lexeme lexeme) {
        if (!lexeme.est(Lexeur.OPERATEUR, "(")) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.element-inattendu",
                    "élément inattendu « {{element}} ».",
                    lexeme.position(), ParametreDeRefus.texte("element", lexeme.texte()));
        }
        avancer();
        entrer(lexeme.position());
        Noeud interieur = ou();
        exigerFermeture();
        profondeur--;
        return interieur;
    }

    private void exigerFermeture() {
        if (!courant().est(Lexeur.OPERATEUR, ")")) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.parenthese-attendue",
                    "une parenthèse fermante « ) » est attendue.",
                    courant().position());
        }
        avancer();
    }

    private void entrer(int position) {
        profondeur++;
        if (profondeur > PROFONDEUR_MAXIMALE) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.trop-imbriquee",
                    "une expression s'imbrique sur au plus {{maximum}} niveaux.", position,
                    ParametreDeRefus.nombre("maximum", PROFONDEUR_MAXIMALE));
        }
    }

    private static boolean estComparaison(Lexeur.Lexeme lexeme) {
        return lexeme.nature().equals(Lexeur.OPERATEUR) && COMPARAISONS.contains(lexeme.texte());
    }

    private Lexeur.Lexeme courant() {
        return lexemes.get(rang);
    }

    private Lexeur.Lexeme avancer() {
        return lexemes.get(rang++);
    }
}
