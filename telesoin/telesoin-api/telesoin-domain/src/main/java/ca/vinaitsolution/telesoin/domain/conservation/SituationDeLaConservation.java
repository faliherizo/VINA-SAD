package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Tout ce qu'il faut pour dire ce qui est échu ce jour-là dans un établissement : son calendrier, ses
 * catégories, ses gels, les faits de ses usagers et de leurs pièces jointes, son fuseau, et les dossiers déjà
 * archivés (ADR-0092), qu'un archivage ne propose pas une seconde fois.
 */
public record SituationDeLaConservation(CalendrierDeConservation calendrier, List<CategorieDeConservation> categories,
                                        List<GelDeConservation> gels, List<FaitsDeLUsager> usagers,
                                        List<FaitsDUnePiece> pieces, LocalDate jour, ZoneId zone,
                                        Set<UUID> archives) {

    /** Une situation sans dossier archivé. */
    public SituationDeLaConservation(CalendrierDeConservation calendrier, List<CategorieDeConservation> categories,
                                     List<GelDeConservation> gels, List<FaitsDeLUsager> usagers,
                                     List<FaitsDUnePiece> pieces, LocalDate jour, ZoneId zone) {
        this(calendrier, categories, gels, usagers, pieces, jour, zone, Set.of());
    }

    /** Une situation sans pièce jointe. */
    public SituationDeLaConservation(CalendrierDeConservation calendrier, List<CategorieDeConservation> categories,
                                     List<GelDeConservation> gels, List<FaitsDeLUsager> usagers, LocalDate jour,
                                     ZoneId zone) {
        this(calendrier, categories, gels, usagers, List.of(), jour, zone);
    }

    public SituationDeLaConservation {
        if (calendrier == null || categories == null || gels == null || usagers == null || pieces == null
                || jour == null || zone == null || archives == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.reperage-echu-exige-calendrier-gels-faits-jour",
                    "Le repérage de l'échu exige le calendrier, les gels, les faits et le jour.");
        }
        categories = List.copyOf(categories);
        gels = List.copyOf(gels);
        usagers = List.copyOf(usagers);
        pieces = List.copyOf(pieces);
        archives = Set.copyOf(archives);
    }
}
