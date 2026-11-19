package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

/**
 * Évaluation d'un arbre d'expression.
 *
 * <p>Logique à trois valeurs (vrai, faux, inconnu), sans court-circuit : les deux opérandes d'un
 * « et » sont toujours évalués, ce qui ne coûte rien en l'absence d'effet et garantit que le
 * navigateur et le serveur suivent exactement le même chemin.
 */
final class Evaluateur {

    private Evaluateur() {
    }

    static Valeur evaluer(Noeud noeud, Environnement environnement) {
        return switch (noeud) {
            case Noeud.Litteral litteral -> litteral.valeur();
            case Noeud.Reference reference -> environnement.valeurDe(reference.nom());
            case Noeud.Unaire unaire -> unaire(unaire.operateur(), evaluer(unaire.operande(), environnement));
            case Noeud.Binaire binaire -> binaire(binaire.operateur(), evaluer(binaire.gauche(), environnement),
                    evaluer(binaire.droite(), environnement));
            case Noeud.Appel appel -> Fonctions.appliquer(appel.fonction(),
                    appel.arguments().stream().map(argument -> evaluer(argument, environnement)).toList(),
                    environnement.aujourdhui());
        };
    }

    private static Valeur unaire(String operateur, Valeur operande) {
        if (operateur.equals("non")) {
            return operande instanceof Valeur.Booleen booleen ? Valeur.booleen(!booleen.valeur()) : Valeur.NUL;
        }
        return operande instanceof Valeur.Nombre nombre ? Valeur.nombre(-nombre.valeur()) : Valeur.NUL;
    }

    private static Valeur binaire(String operateur, Valeur gauche, Valeur droite) {
        return switch (operateur) {
            case "et" -> et(gauche, droite);
            case "ou" -> ou(gauche, droite);
            case "+", "-", "*", "/" -> arithmetique(operateur, gauche, droite);
            case "=" -> egalite(gauche, droite, true);
            case "!=" -> egalite(gauche, droite, false);
            default -> ordre(operateur, gauche, droite);
        };
    }

    private static Valeur et(Valeur gauche, Valeur droite) {
        if (Valeur.FAUX.equals(gauche) || Valeur.FAUX.equals(droite)) {
            return Valeur.FAUX;
        }
        return Valeur.VRAI.equals(gauche) && Valeur.VRAI.equals(droite) ? Valeur.VRAI : Valeur.NUL;
    }

    private static Valeur ou(Valeur gauche, Valeur droite) {
        if (Valeur.VRAI.equals(gauche) || Valeur.VRAI.equals(droite)) {
            return Valeur.VRAI;
        }
        return Valeur.FAUX.equals(gauche) && Valeur.FAUX.equals(droite) ? Valeur.FAUX : Valeur.NUL;
    }

    /** Arithmétique sur deux nombres; la division par zéro est « inconnue », jamais une erreur. */
    private static Valeur arithmetique(String operateur, Valeur gauche, Valeur droite) {
        if (!(gauche instanceof Valeur.Nombre premier) || !(droite instanceof Valeur.Nombre second)) {
            return Valeur.NUL;
        }
        double a = premier.valeur();
        double b = second.valeur();
        return switch (operateur) {
            case "+" -> Valeur.nombre(a + b);
            case "-" -> Valeur.nombre(a - b);
            case "*" -> Valeur.nombre(a * b);
            default -> b == 0 ? Valeur.NUL : Valeur.nombre(a / b);
        };
    }

    private static Valeur egalite(Valeur gauche, Valeur droite, boolean attendue) {
        if (gauche instanceof Valeur.Nulle || gauche instanceof Valeur.Liste || gauche.getClass() != droite.getClass()) {
            return Valeur.NUL;
        }
        return Valeur.booleen(egales(gauche, droite) == attendue);
    }

    /** Ordre entre deux nombres ou deux jours; un texte ne s'ordonne pas. */
    private static Valeur ordre(String operateur, Valeur gauche, Valeur droite) {
        if (!(gauche instanceof Valeur.Nombre || gauche instanceof Valeur.Jour) || gauche.getClass() != droite.getClass()) {
            return Valeur.NUL;
        }
        double a = ordinal(gauche);
        double b = ordinal(droite);
        return Valeur.booleen(switch (operateur) {
            case "<" -> a < b;
            case "<=" -> a <= b;
            case ">" -> a > b;
            default -> a >= b;
        });
    }

    private static double ordinal(Valeur valeur) {
        return valeur instanceof Valeur.Nombre nombre ? nombre.valeur() : ((Valeur.Jour) valeur).jourEpoque();
    }

    /**
     * Égalité de deux valeurs scalaires de même nature; deux natures distinctes ne sont pas égales. Le
     * zéro négatif et le non-nombre ne circulent pas ({@link Valeur#nombre}) : l'égalité des
     * enregistrements suffit.
     */
    static boolean egales(Valeur gauche, Valeur droite) {
        return !(gauche instanceof Valeur.Liste) && gauche.equals(droite);
    }
}
