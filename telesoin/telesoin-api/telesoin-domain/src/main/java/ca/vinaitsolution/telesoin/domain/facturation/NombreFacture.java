package ca.vinaitsolution.telesoin.domain.facturation;

import java.math.BigDecimal;
import java.util.Optional;

/**
 * Un nombre écrit dans un fichier de facture (critère 9.1, ADR-0110), positif et borné à douze chiffres : ni exposant
 * ni signe — « 1E999999 » ne se développe jamais en mémoire.
 */
final class NombreFacture {

    private static final int CHIFFRES_MAXIMUM = 12;

    private NombreFacture() {
    }

    /** Le nombre que dit ce texte; vide s'il n'en est pas un de cette écriture. */
    static Optional<BigDecimal> lire(String texte, EcritureDesValeurs ecriture) {
        String nu = ecriture.dollarTolere() ? sansDollar(texte) : texte;
        if (nu.length() > 2 * CHIFFRES_MAXIMUM) {
            return Optional.empty();
        }
        StringBuilder chiffres = new StringBuilder();
        boolean decimales = false;
        for (char signe : nu.toCharArray()) {
            if (signe >= '0' && signe <= '9') {
                chiffres.append(signe);
            } else if (!decimales && ecriture.decimale().admet(signe)) {
                decimales = true;
                chiffres.append('.');
            } else if (decimales || chiffres.isEmpty() || !ecriture.milliers().estUn(signe)) {
                return Optional.empty();
            }
        }
        return enNombre(chiffres.toString());
    }

    private static Optional<BigDecimal> enNombre(String chiffres) {
        long compte = chiffres.chars().filter(Character::isDigit).count();
        boolean bienForme = compte > 0 && compte <= CHIFFRES_MAXIMUM && !chiffres.startsWith(".")
                && !chiffres.endsWith(".");
        return bienForme ? Optional.of(new BigDecimal(chiffres)) : Optional.empty();
    }

    private static String sansDollar(String texte) {
        if (texte.startsWith("$")) {
            return texte.substring(1).strip();
        }
        return texte.endsWith("$") ? texte.substring(0, texte.length() - 1).strip() : texte;
    }
}
