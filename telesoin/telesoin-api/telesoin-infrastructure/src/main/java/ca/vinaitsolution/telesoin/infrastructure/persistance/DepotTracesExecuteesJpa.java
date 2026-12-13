package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.route.DepotTracesExecutees;
import ca.vinaitsolution.telesoin.domain.route.PositionDeTrace;
import java.time.LocalDate;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tracés des routes exécutées (critère 6.6; ADR-0207, Liquibase 247; ADR-0229), par intervenant et par jour. Une
 * position déjà reçue au même instant est ignorée : renvoyer un lot ne double rien.
 */
@Repository
public class DepotTracesExecuteesJpa implements DepotTracesExecutees {

    private final TracesExecuteesRepository positions;

    public DepotTracesExecuteesJpa(TracesExecuteesRepository positions) {
        this.positions = positions;
    }

    @Override
    @Transactional
    public int ajouter(ContexteAutorisation contexte, String intervenant, LocalDate jour,
                       List<PositionDeTrace> aAjouter) {
        String etablissement = contexte.etablissement().code();
        return aAjouter.stream().mapToInt(position -> positions.ajouter(etablissement, intervenant, jour,
                PositionDeRouteExecuteeJpa.releve(position))).sum();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PositionDeTrace> de(ContexteAutorisation contexte, String intervenant, LocalDate jour) {
        return positions.findByEtablissementAndIntervenantAndJourOrderByReleveeAAsc(contexte.etablissement().code(),
                intervenant, jour).stream().map(PositionDeRouteExecuteeJpa::versDomaine).toList();
    }

    @Override
    @Transactional
    public int oublierAvant(ContexteAutorisation contexte, LocalDate premierJourConserve) {
        return positions.deleteJoursAnterieurs(contexte.etablissement().code(), premierJourConserve);
    }
}
