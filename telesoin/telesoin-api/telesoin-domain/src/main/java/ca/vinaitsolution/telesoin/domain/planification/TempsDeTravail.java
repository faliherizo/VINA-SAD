package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import java.time.ZoneId;
import java.util.List;

/**
 * Ce que la vérification des règles de travail lit d'un intervenant (US-583) : ses autres périodes de travail sur la
 * semaine de l'occurrence et les jours qui la bordent — celles des occurrences qu'on lui assigne dans le même geste
 * comprises —, le fuseau de l'établissement, et les règles du lieu de l'occurrence.
 */
public record TempsDeTravail(List<Intervalle> autresPeriodes, ZoneId fuseau, ReglesDeTravail regles) {

    public TempsDeTravail {
        autresPeriodes = autresPeriodes == null ? List.of() : List.copyOf(autresPeriodes);
        regles = regles == null ? ReglesDeTravail.aucune() : regles;
    }

    /** Aucun contrôle de règle de travail. */
    public static TempsDeTravail sansRegle() {
        return new TempsDeTravail(List.of(), ZoneId.of("UTC"), ReglesDeTravail.aucune());
    }
}
