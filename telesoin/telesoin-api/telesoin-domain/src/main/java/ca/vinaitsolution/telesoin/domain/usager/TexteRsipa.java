package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Les contrôles de texte communs à l'import du RSIPA (ADR-0177) : un texte reçu d'un fichier ou d'un format ne porte
 * ni caractère de contrôle, ni formule de tableur. Une cellule qui commence par =, +, - ou @ deviendrait une formule
 * le jour où le dossier s'exporte et s'ouvre dans un tableur : elle est refusée à l'entrée, et rien de tel n'est
 * conservé.
 */
final class TexteRsipa {

    private static final String SIGNES_DE_FORMULE = "=+-@";

    private TexteRsipa() {
    }

    static boolean aUnControle(String texte) {
        return texte.chars().anyMatch(Character::isISOControl);
    }

    static boolean commenceParUneFormule(String texte) {
        return !texte.isEmpty() && SIGNES_DE_FORMULE.indexOf(texte.charAt(0)) >= 0;
    }

    /** Un texte lu d'une cellule et conservé : sans formule, sans contrôle, d'une longueur bornée. */
    static boolean estAdmissible(String texte, int maximum) {
        return texte.length() <= maximum && !aUnControle(texte) && !commenceParUneFormule(texte);
    }
}
