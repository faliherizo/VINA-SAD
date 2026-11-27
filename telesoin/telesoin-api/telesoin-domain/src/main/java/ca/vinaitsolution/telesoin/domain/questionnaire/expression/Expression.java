package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Expression déclarative d'un formulaire : un calcul, une condition d'affichage ou une validation
 * croisée (critère 4.3 du Devis, ADR-0032).
 *
 * <p>Ce n'est <strong>pas du code</strong>. Le langage n'a ni affectation, ni boucle, ni définition
 * de fonction, ni accès à quoi que ce soit hors des réponses du formulaire et de la date du jour :
 * une expression ne peut que lire et combiner. Rien n'y est jamais passé à un {@code eval} — ni ici,
 * ni dans le navigateur, qui a son propre analyseur, construit sur la même grammaire et vérifié
 * contre les mêmes cas.
 *
 * <p>L'objet garde le texte saisi, qui est ce que l'on conserve et affiche, et l'arbre analysé, qui
 * est ce que l'on évalue. Une expression invalide ne se construit pas.
 */
public final class Expression {

    /**
     * Version du langage (ADR-0140) : grammaire, fonctions, bornes, arithmétique et écriture des nombres. Elle change
     * dès que l'un d'eux change, et le paquet de tournée la porte : un appareil qui ne connaît pas cette version ne
     * remplit pas hors ligne un formulaire qui en use — il calculerait autre chose que le serveur.
     */
    public static final int VERSION_DU_LANGAGE = 1;

    private final String source;
    private final Noeud racine;

    private Expression(String source, Noeud racine) {
        this.source = source;
        this.racine = racine;
    }

    /**
     * Analyse une expression.
     *
     * @throws ExpressionInvalide si le texte n'appartient pas au langage ou dépasse ses bornes
     */
    public static Expression analyser(String source) {
        String nettoyee = source == null ? null : source.trim();
        return new Expression(nettoyee, Analyseur.analyser(nettoyee));
    }

    public Valeur evaluer(Environnement environnement) {
        return Evaluateur.evaluer(racine, environnement);
    }

    /** Codes de question que l'expression lit — pour vérifier qu'ils existent et qu'ils précèdent. */
    public Set<String> references() {
        Set<String> trouvees = new LinkedHashSet<>();
        collecter(racine, trouvees);
        return trouvees;
    }

    private static void collecter(Noeud noeud, Set<String> trouvees) {
        switch (noeud) {
            case Noeud.Reference reference -> trouvees.add(reference.nom());
            case Noeud.Unaire unaire -> collecter(unaire.operande(), trouvees);
            case Noeud.Binaire binaire -> {
                collecter(binaire.gauche(), trouvees);
                collecter(binaire.droite(), trouvees);
            }
            case Noeud.Appel appel -> appel.arguments().forEach(argument -> collecter(argument, trouvees));
            case Noeud.Litteral litteral -> {
                // Un littéral ne lit rien.
            }
        }
    }

    public String source() {
        return source;
    }

    @Override
    public boolean equals(Object autre) {
        return autre instanceof Expression expression && expression.source.equals(source);
    }

    @Override
    public int hashCode() {
        return source.hashCode();
    }

    @Override
    public String toString() {
        return source;
    }
}
