package ca.vinaitsolution.telesoin.application.incident;

import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.IncidentDExploitation;
import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import ca.vinaitsolution.telesoin.domain.incident.SyntheseDesIncidents;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/**
 * La rubrique « incidents significatifs » du rapport d'exploitation d'un mois (Devis 13.8; ADR-0100), telle que
 * l'écran et l'API la rendent. Les durées sont en minutes entières; une valeur absente est {@code null} — un
 * incident en cours n'a pas encore de durée de rétablissement.
 *
 * @param source d'où viennent les incidents, dit au rapport plutôt que supposé
 */
public record VueDesIncidents(String mois, String fuseau, Instant debut, Instant fin, String source,
                              List<Compte> parGravite, long enCours, long ciblesDepassees,
                              Long plusLongRetablissementMinutes, List<Incident> incidents) {

    static final String SOURCE = "Registre des incidents de Télésoin, alimenté par Alertmanager (règles "
            + "telesoin/outils/supervision/regles-prometheus.yml); délais de prise en charge et mesures correctives : "
            + "outil de billetterie à désigner (Q-14.1).";

    /** Le nombre d'incidents d'une gravité. */
    public record Compte(GraviteDIncident gravite, long nombre) {
    }

    /** Un incident, avec son délai de rétablissement au regard de la cible de sa gravité. */
    public record Incident(String empreinte, String alerte, GraviteDIncident gravite, String resume, Instant debutA,
                           Instant retabliA, Long dureeMinutes, RespectDeLaCible respectDeLaCible, int notifications) {
    }

    static VueDesIncidents de(YearMonth mois, ZoneId fuseau, SyntheseDesIncidents synthese, Instant maintenant) {
        return new VueDesIncidents(mois.toString(), fuseau.getId(), synthese.periode().debut(),
                synthese.periode().fin(), SOURCE,
                synthese.parGravite().entrySet().stream().map(compte -> new Compte(compte.getKey(), compte.getValue()))
                        .toList(),
                synthese.enCours(), synthese.ciblesDepassees(),
                synthese.plusLongRetablissement().map(Duration::toMinutes).orElse(null),
                synthese.incidents().stream().map(incident -> incident(incident, maintenant)).toList());
    }

    private static Incident incident(IncidentDExploitation incident, Instant maintenant) {
        return new Incident(incident.empreinte().valeur(), incident.alerte(), incident.gravite(), incident.resume(),
                incident.debutA(), incident.retabliA().orElse(null),
                incident.dureeDeRetablissement().map(Duration::toMinutes).orElse(null),
                incident.respectDeLaCible(maintenant), incident.notifications());
    }
}
