package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Ce qu'un graphique montre, tiré des groupes lus (critère 11.3, ADR-0139).
 *
 * <p>Les règles de présentation sont ici, et non à l'écran, pour que le tableau de données équivalent — l'alternative
 * textuelle du graphique — montre exactement les mêmes points : un anneau garde ses plus grandes parts et réunit les
 * autres, barres et lignes s'arrêtent à leur plafond et le disent, un indicateur n'a qu'une valeur.
 *
 * @param tronque vrai si des groupes au-delà du plafond ne sont pas montrés
 */
public record DonneesDeGraphique(TypeDeGraphique type, List<PointDeGraphique> points, boolean tronque) {

    /** Les parts qu'un anneau montre au plus, « autres » comprise : au-delà, l'œil ne compare plus. */
    public static final int PARTS_AU_PLUS = 6;

    public DonneesDeGraphique {
        points = List.copyOf(points);
    }

    /** Les points à montrer pour cette requête, à partir des groupes lus dans l'ordre des groupes. */
    public static DonneesDeGraphique composer(RequeteDeGraphique requete, List<PointDeGraphique> lus) {
        return switch (requete.type()) {
            case INDICATEUR -> indicateur(lus);
            case ANNEAU -> anneau(lus);
            case BARRES, LIGNES -> borne(requete.type(), lus);
        };
    }

    private static DonneesDeGraphique indicateur(List<PointDeGraphique> lus) {
        PointDeGraphique valeur = lus.isEmpty() ? PointDeGraphique.de(new Cellule.Vide(), null) : lus.getFirst();
        return new DonneesDeGraphique(TypeDeGraphique.INDICATEUR, List.of(valeur), false);
    }

    private static DonneesDeGraphique borne(TypeDeGraphique type, List<PointDeGraphique> lus) {
        boolean tronque = lus.size() > type.pointsAuPlus();
        return new DonneesDeGraphique(type, tronque ? lus.subList(0, type.pointsAuPlus()) : lus, tronque);
    }

    private static DonneesDeGraphique anneau(List<PointDeGraphique> lus) {
        if (lus.size() > RequeteDeGraphique.GROUPES_D_UN_ANNEAU_AU_PLUS) {
            throw new RegleMetierViolee("refus.domaine.analytique.anneau-trop-de-groupes",
                    "Plus de 1000 groupes : un anneau ne les montrerait pas. Choisissez des barres, ou filtrez.");
        }
        List<PointDeGraphique> parts = lus.stream().filter(point -> point.nombre().isPresent())
                .sorted(Comparator.comparing((PointDeGraphique point) -> point.nombre().orElseThrow()).reversed())
                .toList();
        if (parts.stream().anyMatch(point -> point.nombre().orElseThrow().signum() < 0)) {
            throw new RegleMetierViolee("refus.domaine.analytique.anneau-part-negative",
                    "Un anneau ne montre pas de part négative : choisissez des barres.");
        }
        if (parts.size() <= PARTS_AU_PLUS) {
            return new DonneesDeGraphique(TypeDeGraphique.ANNEAU, parts, false);
        }
        List<PointDeGraphique> gardees = parts.subList(0, PARTS_AU_PLUS - 1);
        BigDecimal reste = parts.subList(PARTS_AU_PLUS - 1, parts.size()).stream()
                .map(point -> point.nombre().orElseThrow()).reduce(BigDecimal.ZERO, BigDecimal::add);
        PointDeGraphique autres = new PointDeGraphique(new Cellule.Vide(), new Cellule.Nombre(reste), true);
        return new DonneesDeGraphique(TypeDeGraphique.ANNEAU, Stream.concat(gardees.stream(), Stream.of(autres))
                .toList(), false);
    }
}
