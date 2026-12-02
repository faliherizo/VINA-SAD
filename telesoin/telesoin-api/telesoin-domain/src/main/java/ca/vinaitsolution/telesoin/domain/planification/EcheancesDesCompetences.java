package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Le relevé des échéances à venir des compétences reconnues (US-582, ADR-0185), en fonction pure : ce qui échoit
 * dans l'horizon choisi, et ce qui est déjà échu — une compétence échue qu'on oublierait serait le pire des cas.
 * Une compétence sans date de validité n'y paraît jamais.
 *
 * <p>Le jour du relevé vient de l'appelant, au calendrier de l'établissement : le domaine ne lit pas l'horloge.
 */
public final class EcheancesDesCompetences {

    /** L'horizon tant que l'établissement n'en a pas fixé d'autre : deux mois, le temps d'organiser un renouvellement. */
    public static final int HORIZON_PAR_DEFAUT = 60;
    public static final int HORIZON_MINIMAL = 1;
    public static final int HORIZON_MAXIMAL = 365;

    private EcheancesDesCompetences() {
    }

    /**
     * Les échéances, de la plus ancienne à la plus lointaine, puis par intervenant.
     *
     * @throws RegleMetierViolee si l'horizon sort des bornes
     */
    public static List<EcheanceDeCompetence> releve(Collection<CompetenceDIntervenant> competences,
                                                    LocalDate aujourdHui, int horizonEnJours) {
        if (horizonEnJours < HORIZON_MINIMAL || horizonEnJours > HORIZON_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.planification.horizon-des-echeances-borne",
                    "L'horizon du relevé des échéances compte entre {{minimum}} et {{maximum}} jours.",
                    ParametreDeRefus.texte("minimum", String.valueOf(HORIZON_MINIMAL)),
                    ParametreDeRefus.texte("maximum", String.valueOf(HORIZON_MAXIMAL)));
        }
        LocalDate limite = aujourdHui.plusDays(horizonEnJours);
        return competences.stream()
                .filter(competence -> competence.valideJusquau().filter(date -> !date.isAfter(limite)).isPresent())
                .map(competence -> echeance(competence, aujourdHui))
                .sorted(Comparator.comparingLong(EcheanceDeCompetence::jours)
                        .thenComparing(echeance -> echeance.competence().intervenant()))
                .toList();
    }

    private static EcheanceDeCompetence echeance(CompetenceDIntervenant competence, LocalDate aujourdHui) {
        long jours = ChronoUnit.DAYS.between(aujourdHui, competence.valideJusquau().orElseThrow());
        return new EcheanceDeCompetence(competence, competence.estValideLe(aujourdHui) ? EtatDEcheance.A_ECHOIR
                : EtatDEcheance.ECHUE, jours);
    }
}
