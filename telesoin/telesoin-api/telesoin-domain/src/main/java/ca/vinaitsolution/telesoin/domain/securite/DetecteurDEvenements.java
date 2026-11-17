package ca.vinaitsolution.telesoin.domain.securite;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;

/**
 * Règle de détection : des occurrences relevées dans la fenêtre, quels sujets franchissent leur seuil.
 *
 * <p>Une occurrence déjà comptée dans une détection proposée ne l'est pas une seconde fois : chaque
 * passage ne regarde, pour un sujet, que ce qui suit la dernière occurrence déjà proposée. Sans cela,
 * une fenêtre d'une heure parcourue toutes les cinq minutes proposerait douze fois le même incident.
 */
public final class DetecteurDEvenements {

    private final SeuilsDeDetection seuils;

    public DetecteurDEvenements(SeuilsDeDetection seuils) {
        this.seuils = seuils;
    }

    /**
     * @param anterieures détections déjà proposées pour l'établissement, qualifiées ou non
     * @return un constat par sujet qui franchit son seuil, dans l'ordre des règles puis des sujets
     */
    public List<Constat> constater(Collection<Occurrence> occurrences, Collection<Detection> anterieures,
                                   Instant maintenant) {
        Instant debut = maintenant.minus(seuils.fenetre());
        Map<SujetObserve, Instant> dejaProposees = dernieresProposees(anterieures);
        Map<SujetObserve, List<Instant>> parSujet = occurrences.stream()
                .filter(occurrence -> occurrence.a().isAfter(debut) && !occurrence.a().isAfter(maintenant))
                .filter(occurrence -> occurrence.a().isAfter(dejaProposees.getOrDefault(occurrence.sujet(), Instant.MIN)))
                .collect(Collectors.groupingBy(Occurrence::sujet, TreeMap::new,
                        Collectors.mapping(Occurrence::a, Collectors.toList())));
        return parSujet.entrySet().stream()
                .filter(entree -> entree.getValue().size() >= seuils.seuilDe(entree.getKey().regle()))
                .map(entree -> new Constat(entree.getKey(), Decompte.de(entree.getValue()),
                        new CritereDeDetection(seuils.seuilDe(entree.getKey().regle()), seuils.fenetre()), maintenant))
                .toList();
    }

    private static Map<SujetObserve, Instant> dernieresProposees(Collection<Detection> anterieures) {
        Map<SujetObserve, Instant> dernieres = new HashMap<>();
        for (Detection detection : anterieures) {
            dernieres.merge(detection.constat().sujet(), detection.constat().decompte().derniere(),
                    BinaryOperator.maxBy(Comparator.naturalOrder()));
        }
        return dernieres;
    }
}
