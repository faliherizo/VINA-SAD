package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.ArrayList;
import java.util.List;

/**
 * Découpage d'une expression en éléments.
 *
 * <p>Tout est borné avant même l'analyse : longueur du texte, nombre d'éléments, longueur d'un
 * nombre, d'un texte et d'un nom. Une expression est saisie par un administrateur, mais elle est
 * évaluée à chaque frappe dans le navigateur de l'intervenante et à chaque enregistrement au
 * serveur : rien ne doit pouvoir y coûter plus qu'une poignée de microsecondes.
 *
 * <p>Seuls les caractères ASCII sont admis hors des textes entre apostrophes : un nom accentué ou
 * un signe typographique serait lu différemment selon la plateforme.
 */
final class Lexeur {

    static final String NOMBRE = "NOMBRE";
    static final String TEXTE = "TEXTE";
    static final String NOM = "NOM";
    static final String OPERATEUR = "OPERATEUR";
    static final String FIN = "FIN";

    static final int LONGUEUR_MAXIMALE = 500;
    static final int ELEMENTS_MAXIMUM = 200;
    private static final int CHIFFRES_MAXIMUM = 15;
    private static final int TEXTE_MAXIMUM = 200;
    private static final int NOM_MAXIMUM = 64;

    /** Un élément : sa nature, son texte, et sa position dans la source (à partir de 0). */
    record Lexeme(String nature, String texte, int position) {

        boolean est(String nature, String texte) {
            return this.nature.equals(nature) && this.texte.equals(texte);
        }
    }

    private final String source;
    private final List<Lexeme> lexemes = new ArrayList<>();
    private int curseur;

    private Lexeur(String source) {
        this.source = source;
    }

    static List<Lexeme> decouper(String source) {
        if (source == null || source.isBlank()) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.vide", "l'expression est vide.", 0);
        }
        if (source.length() > LONGUEUR_MAXIMALE) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.trop-longue",
                    "une expression tient en {{maximum}} caractères.",
                    LONGUEUR_MAXIMALE, ParametreDeRefus.nombre("maximum", LONGUEUR_MAXIMALE));
        }
        Lexeur lexeur = new Lexeur(source);
        lexeur.parcourir();
        return List.copyOf(lexeur.lexemes);
    }

    private void parcourir() {
        while (curseur < source.length()) {
            char courant = source.charAt(curseur);
            if (estEspace(courant)) {
                curseur++;
            } else if (estChiffre(courant)) {
                lireNombre();
            } else if (courant == '\'') {
                lireTexte();
            } else if (estDebutDeNom(courant)) {
                lireNom();
            } else {
                lireOperateur(courant);
            }
        }
        lexemes.add(new Lexeme(FIN, "", source.length()));
    }

    private void lireNombre() {
        int debut = curseur;
        avancerTantQueChiffre();
        if (curseur < source.length() && source.charAt(curseur) == '.') {
            curseur++;
            if (curseur >= source.length() || !estChiffre(source.charAt(curseur))) {
                throw new ExpressionInvalide("refus.domaine.questionnaire.expression.chiffre-apres-le-point",
                        "un chiffre est attendu après le point décimal.", curseur);
            }
            avancerTantQueChiffre();
        }
        String texte = source.substring(debut, curseur);
        if (texte.replace(".", "").length() > CHIFFRES_MAXIMUM) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.trop-de-chiffres",
                    "un nombre compte au plus {{maximum}} chiffres.",
                    debut, ParametreDeRefus.nombre("maximum", CHIFFRES_MAXIMUM));
        }
        ajouter(NOMBRE, texte, debut);
    }

    private void lireTexte() {
        int debut = curseur;
        int fin = source.indexOf('\'', debut + 1);
        if (fin < 0) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.texte-non-referme",
                    "le texte ouvert par une apostrophe n'est pas refermé.", debut);
        }
        String texte = source.substring(debut + 1, fin);
        if (texte.length() > TEXTE_MAXIMUM) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.texte-trop-long",
                    "un texte compte au plus {{maximum}} caractères.",
                    debut, ParametreDeRefus.nombre("maximum", TEXTE_MAXIMUM));
        }
        curseur = fin + 1;
        ajouter(TEXTE, texte, debut);
    }

    private void lireNom() {
        int debut = curseur;
        while (curseur < source.length() && (estDebutDeNom(source.charAt(curseur))
                || estChiffre(source.charAt(curseur)))) {
            curseur++;
        }
        if (curseur - debut > NOM_MAXIMUM) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.nom-trop-long",
                    "un nom compte au plus {{maximum}} caractères.",
                    debut, ParametreDeRefus.nombre("maximum", NOM_MAXIMUM));
        }
        ajouter(NOM, source.substring(debut, curseur), debut);
    }

    private void lireOperateur(char courant) {
        int debut = curseur;
        String deux = curseur + 1 < source.length() ? source.substring(curseur, curseur + 2) : "";
        if (deux.equals("!=") || deux.equals("<=") || deux.equals(">=")) {
            curseur += 2;
            ajouter(OPERATEUR, deux, debut);
            return;
        }
        if ("+-*/(),=<>".indexOf(courant) < 0) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.caractere-inattendu",
                    "caractère inattendu « {{caractere}} ».",
                    debut, ParametreDeRefus.texte("caractere", String.valueOf(courant)));
        }
        curseur++;
        ajouter(OPERATEUR, String.valueOf(courant), debut);
    }

    private void ajouter(String nature, String texte, int position) {
        if (lexemes.size() >= ELEMENTS_MAXIMUM) {
            throw new ExpressionInvalide("refus.domaine.questionnaire.expression.trop-d-elements",
                    "une expression compte au plus {{maximum}} éléments.", position,
                    ParametreDeRefus.nombre("maximum", ELEMENTS_MAXIMUM));
        }
        lexemes.add(new Lexeme(nature, texte, position));
    }

    private void avancerTantQueChiffre() {
        while (curseur < source.length() && estChiffre(source.charAt(curseur))) {
            curseur++;
        }
    }

    private static boolean estEspace(char caractere) {
        return caractere == ' ' || caractere == '\t' || caractere == '\n' || caractere == '\r';
    }

    private static boolean estChiffre(char caractere) {
        return caractere >= '0' && caractere <= '9';
    }

    private static boolean estDebutDeNom(char caractere) {
        return (caractere >= 'a' && caractere <= 'z') || (caractere >= 'A' && caractere <= 'Z') || caractere == '_';
    }
}
