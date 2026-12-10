package ca.vinaitsolution.telesoin.infrastructure.analytique;

import ca.vinaitsolution.telesoin.application.analytique.EchecsDuFlux;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Échecs du flux analytique retenus par l'instance (ADR-0210) : le poste de développement et les essais
 * ({@code telesoin.debit.compteur=instance}). Derrière un répartiteur, chaque instance compterait pour elle seule;
 * la production retient les échecs en base ({@code EchecsDuFluxJdbc}).
 */
public class EchecsDuFluxEnMemoire implements EchecsDuFlux {

    private final Map<String, List<Instant>> parCle = new ConcurrentHashMap<>();

    @Override
    public void noter(String cle, Instant moment, Instant limite) {
        parCle.replaceAll((autre, serie) -> sansLesAnciens(serie, limite));
        parCle.values().removeIf(List::isEmpty);
        parCle.merge(cle, List.of(moment), EchecsDuFluxEnMemoire::ajouter);
    }

    @Override
    public List<Instant> depuis(String cle, Instant limite) {
        return sansLesAnciens(parCle.getOrDefault(cle, List.of()), limite).stream().sorted().toList();
    }

    @Override
    public void effacer(String cle) {
        parCle.remove(cle);
    }

    private static List<Instant> sansLesAnciens(List<Instant> serie, Instant limite) {
        return serie.stream().filter(echec -> echec.isAfter(limite)).toList();
    }

    private static List<Instant> ajouter(List<Instant> serie, List<Instant> nouveaux) {
        List<Instant> reunis = new ArrayList<>(serie);
        reunis.addAll(nouveaux);
        return List.copyOf(reunis);
    }
}
