package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Tout ce qu'il faut pour dire ce qui est échu ce jour-là dans un établissement : son calendrier, ses
 * catégories, ses gels, les faits de ses usagers et de leurs pièces jointes, et son fuseau.
 */
public record SituationDeLaConservation(CalendrierDeConservation calendrier, List<CategorieDeConservation> categories,
                                        List<GelDeConservation> gels, List<FaitsDeLUsager> usagers,
                                        List<FaitsDUnePiece> pieces, LocalDate jour, ZoneId zone) {

    /** Une situation sans pièce jointe. */
    public SituationDeLaConservation(CalendrierDeConservation calendrier, List<CategorieDeConservation> categories,
                                     List<GelDeConservation> gels, List<FaitsDeLUsager> usagers, LocalDate jour,
                                     ZoneId zone) {
        this(calendrier, categories, gels, usagers, List.of(), jour, zone);
    }

    public SituationDeLaConservation {
        if (calendrier == null || categories == null || gels == null || usagers == null || pieces == null
                || jour == null || zone == null) {
            throw new RegleMetierViolee("Le repérage de l'échu exige le calendrier, les gels, les faits et le jour.");
        }
        categories = List.copyOf(categories);
        gels = List.copyOf(gels);
        usagers = List.copyOf(usagers);
        pieces = List.copyOf(pieces);
    }
}
