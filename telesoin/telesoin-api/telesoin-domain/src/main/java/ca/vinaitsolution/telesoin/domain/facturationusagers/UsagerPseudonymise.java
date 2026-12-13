package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.cles.SelDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * L'identifiant pseudonymisé d'un usager dans le détail d'un relevé (US-630, ADR-0250; sel de l'ADR-0101).
 *
 * <p>Calculé sous le sel de l'établissement, mais <strong>préfixé de la finalité</strong> « facturation » : le même
 * usager n'a pas le même pseudonyme dans un relevé et dans une extraction d'évaluation. Deux finalités, deux portées
 * — on ne recoupe pas une facture et un jeu de recherche sans une décision explicite.
 */
public record UsagerPseudonymise(String valeur) {

    private static final String FINALITE = "facturation";
    private static final int LONGUEUR = 16;
    private static final Pattern FORME = Pattern.compile("[0-9a-f]{16}");

    public UsagerPseudonymise {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.pseudonyme-seize-chiffres",
                    "Un pseudonyme de facturation compte seize chiffres hexadécimaux minuscules.");
        }
    }

    public static UsagerPseudonymise de(IdentifiantUsager usager, SelDePseudonymisation sel) {
        return new UsagerPseudonymise(Condensat.sha256(FINALITE + ":" + sel.valeur() + ":" + usager.valeur())
                .substring(0, LONGUEUR));
    }

    @Override
    public String toString() {
        return valeur;
    }
}
