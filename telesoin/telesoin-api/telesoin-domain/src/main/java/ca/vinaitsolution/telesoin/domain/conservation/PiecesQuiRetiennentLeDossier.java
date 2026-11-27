package ca.vinaitsolution.telesoin.domain.conservation;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La règle d'une catégorie documentaire l'emporte sur celle du dossier (critère 3.7, ADR-0138) : une pièce jointe
 * que la règle fixée de sa catégorie conserve encore retient la destruction du dossier entier, qui l'emporterait
 * avec lui.
 *
 * <p>Une règle est « fixée » si elle dit une durée en mois ou une conservation permanente; une règle à fixer ne
 * retient rien, comme avant (ADR-0091 : elle n'épure rien non plus). Pour une catégorie documentaire, la plus
 * longue des règles fixées qui la désignent l'emporte; une conservation permanente, ou un gel de l'une de ces
 * catégories, retient tout dossier qui porte une pièce de la catégorie. L'archivage n'est pas retenu : il conserve
 * les pièces dans le paquet, il ne les efface pas.
 */
final class PiecesQuiRetiennentLeDossier {

    /** Ce qui retient les pièces d'une catégorie documentaire : toujours, ou celles déposées depuis le seuil. */
    private record Retenue(boolean toujours, LocalDate seuil) {

        boolean retient(FaitsDUnePiece piece, ZoneId zone) {
            return toujours || !piece.deposeeAvant(seuil, zone);
        }
    }

    private final Map<String, Retenue> parCategorie;
    private final List<FaitsDUnePiece> pieces;
    private final ZoneId zone;

    private PiecesQuiRetiennentLeDossier(Map<String, Retenue> parCategorie, List<FaitsDUnePiece> pieces, ZoneId zone) {
        this.parCategorie = parCategorie;
        this.pieces = pieces;
        this.zone = zone;
    }

    static PiecesQuiRetiennentLeDossier de(SituationDeLaConservation situation) {
        List<CategorieDeConservation> visees = situation.categories().stream()
                .filter(categorie -> categorie.gouverne(ObjetConserve.PIECES_JOINTES)).toList();
        Map<String, Retenue> parCategorie = new TreeMap<>();
        visees.stream().flatMap(categorie -> categorie.categorieDePiece().stream()).distinct()
                .forEach(code -> retenue(situation, visees.stream()
                        .filter(categorie -> categorie.gouverneLesPieces(code)).toList())
                        .ifPresent(retenue -> parCategorie.put(code, retenue)));
        return new PiecesQuiRetiennentLeDossier(parCategorie, situation.pieces(), situation.zone());
    }

    private static Optional<Retenue> retenue(SituationDeLaConservation situation,
                                             List<CategorieDeConservation> regissantes) {
        boolean toujours = false;
        int mois = 0;
        for (CategorieDeConservation categorie : regissantes) {
            boolean gelee = situation.gels().stream().anyMatch(gel -> gel.suspendLaCategorie(categorie.id()));
            Optional<DureeDeConservation> duree = situation.calendrier().enVigueur(categorie.id(), situation.jour())
                    .map(regle -> regle.termes().duree());
            toujours = toujours || gelee || duree.filter(DureeDeConservation::permanente).isPresent();
            mois = Math.max(mois, duree.filter(DureeDeConservation::estEnMois).map(DureeDeConservation::mois)
                    .orElse(0));
        }
        if (!toujours && mois == 0) {
            return Optional.empty();
        }
        return Optional.of(new Retenue(toujours, situation.jour().minusMonths(mois)));
    }

    /** Les codes des catégories documentaires dont une pièce au dossier de cet usager retient sa destruction. */
    Set<String> retiennent(UUID usager) {
        return pieces.stream().filter(piece -> piece.usager().equals(usager))
                .filter(piece -> Optional.ofNullable(parCategorie.get(piece.codeCategorie()))
                        .filter(retenue -> retenue.retient(piece, zone)).isPresent())
                .map(FaitsDUnePiece::codeCategorie).collect(Collectors.toCollection(TreeSet::new));
    }
}
