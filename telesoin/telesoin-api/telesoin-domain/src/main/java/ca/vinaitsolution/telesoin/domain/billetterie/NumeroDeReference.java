package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Le numéro de référence d'une demande de soutien (Devis 14.1, 14.2; ADR-0105) : ce que le demandeur cite pour la
 * suivre, au téléphone comme à l'écran. Lisible et sans renseignement : {@code SOU-AAAA-NNNNNN}, l'année de l'ouverture
 * puis un rang propre à cette année, unique sur toute la plateforme.
 */
public record NumeroDeReference(String valeur) {

    static final int RANG_MAXIMAL = 999_999;
    private static final Pattern FORME = Pattern.compile("SOU-(\\d{4})-(\\d{6})");

    public NumeroDeReference {
        Matcher forme = valeur == null ? null : FORME.matcher(valeur);
        if (forme == null || !forme.matches() || Integer.parseInt(forme.group(2)) == 0) {
            throw new RegleMetierViolee("refus.domaine.billetterie.numero-reference-soutien-forme-sou-aaaa-nnnnnn",
                    "Un numéro de référence de soutien a la forme SOU-AAAA-NNNNNN.");
        }
    }

    /** Le numéro du rang donné dans l'année donnée. */
    public static NumeroDeReference de(int annee, long rang) {
        if (annee < 2000 || annee > 9999 || rang < 1 || rang > RANG_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.billetterie.rang-hors-bornes-numero-reference-annee",
                    "Rang {{rang}} hors des bornes d'un numéro de référence de l'année {{annee}}.",
                    ParametreDeRefus.texte("rang", String.valueOf(rang)),
                    ParametreDeRefus.texte("annee", String.valueOf(annee)));
        }
        return new NumeroDeReference("SOU-%04d-%06d".formatted(annee, rang));
    }

    public int annee() {
        return Integer.parseInt(valeur.substring(4, 8));
    }
}
