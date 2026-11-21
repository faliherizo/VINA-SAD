package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.List;
import java.util.Set;

/**
 * Ce qui prouve un conflit d'assignation (ADR-0040, ADR-0055) : les périodes en cause, les compétences
 * manquantes, ou les consignes de sécurité qui exigent deux intervenants; vide quand la nature se suffit à
 * elle-même (permission manquante).
 */
public record PreuveDeConflit(List<Intervalle> periodes, Set<IdentifiantValeur> competences, List<String> consignes) {

    public PreuveDeConflit {
        periodes = periodes == null ? List.of() : List.copyOf(periodes);
        competences = competences == null ? Set.of() : Set.copyOf(competences);
        consignes = consignes == null ? List.of() : List.copyOf(consignes);
    }

    public static PreuveDeConflit aucune() {
        return new PreuveDeConflit(List.of(), Set.of(), List.of());
    }

    public static PreuveDeConflit periodes(List<Intervalle> periodes) {
        return new PreuveDeConflit(periodes, Set.of(), List.of());
    }

    public static PreuveDeConflit competences(Set<IdentifiantValeur> competences) {
        return new PreuveDeConflit(List.of(), competences, List.of());
    }

    public static PreuveDeConflit consignes(List<String> consignes) {
        return new PreuveDeConflit(List.of(), Set.of(), consignes);
    }
}
