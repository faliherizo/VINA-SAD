package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Le tracé manuscrit de la signature (ADR-0103), sous la forme d'un chemin vectoriel SVG — « M x y L x y … » dans un
 * cadre de {@value #LARGEUR} × {@value #HAUTEUR} — que l'écran web et l'application mobile produisent de la même façon.
 * Vectoriel plutôt qu'une image : léger, sans métadonnées d'appareil, et rendu tel quel là où la preuve se consulte.
 */
public record TraceManuscrite(String chemin) {

    public static final int LARGEUR = 300;
    public static final int HAUTEUR = 150;
    static final int LONGUEUR_MAXIMALE = 20_000;
    static final int SEGMENTS_MINIMAUX = 5;

    private static final Pattern CHEMIN = Pattern.compile("(M \\d{1,3} \\d{1,3}( L \\d{1,3} \\d{1,3})*)( M \\d{1,3} "
            + "\\d{1,3}( L \\d{1,3} \\d{1,3})*)*");

    public TraceManuscrite {
        if (chemin == null || chemin.length() > LONGUEUR_MAXIMALE || !CHEMIN.matcher(chemin).matches()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.trace-signature-chemin-m-x-x-plus",
                    "Le tracé de la signature est un chemin « M x y L x y … » d'au plus {{longueurMaximale}} caractères.",
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(LONGUEUR_MAXIMALE)));
        }
        if (chemin.split(" L ", -1).length - 1 < SEGMENTS_MINIMAUX) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.trace-trop-court-signature-faites-signer-nouveau",
                    "Le tracé est trop court pour une signature : faites signer de nouveau, ou "
                    + "faites taper le nom.");
        }
    }

    /** L'empreinte SHA-256 du tracé, citée dans le récapitulatif scellé. */
    public String empreinte() {
        return SceauDeLaPreuve.empreinteDe(chemin);
    }
}
