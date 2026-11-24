package ca.vinaitsolution.telesoin.domain.conservation;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Repère les pièces jointes échues, catégorie documentaire par catégorie documentaire (Devis 16.19, ADR-0091).
 *
 * <p>Une catégorie de conservation des pièces jointes qui ne désigne aucune catégorie documentaire n'épure rien,
 * et le dit. Pour une catégorie documentaire, les règles de toutes les catégories de conservation qui la
 * désignent s'appliquent ensemble : la plus longue fixe le seuil, et une seule sans durée en mois, ou gelée,
 * retient tout. Une pièce déposée avant le seuil est échue; le gel de son usager la retient.
 */
final class PiecesEchues {

    private PiecesEchues() {
    }

    static List<ElementDEpuration> reperer(SituationDeLaConservation situation, List<String> raisons) {
        List<CategorieDeConservation> visees = situation.categories().stream()
                .filter(categorie -> categorie.gouverne(ObjetConserve.PIECES_JOINTES)).toList();
        visees.stream().filter(categorie -> categorie.categorieDePiece().isEmpty())
                .forEach(categorie -> raisons.add("« %s » ne désigne aucune catégorie de pièce jointe : rien n'en est "
                        .formatted(categorie.libelle()) + "épuré."));
        Set<String> codes = visees.stream().flatMap(categorie -> categorie.categorieDePiece().stream())
                .collect(Collectors.toCollection(TreeSet::new));
        List<ElementDEpuration> echues = new ArrayList<>();
        for (String code : codes) {
            echues.addAll(deLaCategorie(situation, code, visees.stream()
                    .filter(categorie -> categorie.gouverneLesPieces(code)).toList(), raisons));
        }
        return echues;
    }

    private static List<ElementDEpuration> deLaCategorie(SituationDeLaConservation situation, String code,
                                                         List<CategorieDeConservation> regissantes,
                                                         List<String> raisons) {
        Optional<List<RegleDeConservation>> regles = RepereurDEcheances.reglesEnMois(situation, regissantes, raisons);
        if (regles.isEmpty()) {
            return List.of();
        }
        int mois = regles.get().stream().mapToInt(regle -> regle.termes().duree().mois()).max().orElseThrow();
        LocalDate seuil = situation.jour().minusMonths(mois);
        String fondement = "Catégorie de pièce jointe « %s » — %s".formatted(code,
                RepereurDEcheances.fondement(regles.get()));
        Map<UUID, List<FaitsDUnePiece>> parUsager = situation.pieces().stream()
                .filter(piece -> piece.codeCategorie().equals(code) && piece.deposeeAvant(seuil, situation.zone()))
                .collect(Collectors.groupingBy(FaitsDUnePiece::usager, LinkedHashMap::new, Collectors.toList()));
        List<ElementDEpuration> echues = new ArrayList<>();
        int retenues = 0;
        for (Map.Entry<UUID, List<FaitsDUnePiece>> siennes : parUsager.entrySet()) {
            UUID usager = siennes.getKey();
            if (situation.gels().stream().anyMatch(gel -> gel.suspendLUsager(usager))) {
                retenues += siennes.getValue().size();
            } else {
                echues.add(ElementDEpuration.pieces(usager, siennes.getValue().getFirst().categorie(), seuil,
                        siennes.getValue().size(), fondement));
            }
        }
        if (retenues > 0) {
            raisons.add("%d pièce(s) jointe(s) échue(s) de la catégorie « %s » retenue(s) par un gel."
                    .formatted(retenues, code));
        }
        return echues;
    }
}
