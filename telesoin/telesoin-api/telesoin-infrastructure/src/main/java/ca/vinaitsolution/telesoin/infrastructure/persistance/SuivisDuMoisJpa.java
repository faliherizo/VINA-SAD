package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.facturationusagers.MoisDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.PeriodeSuspendue;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuiviDuMois;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Lecture des épisodes de suivi d'un mois pour la facturation (US-630, ADR-0250). Les jours se comptent au calendrier
 * de l'établissement, pas à celui du serveur : un épisode ouvert le 31 à 22 h à Montréal appartient au mois du 31.
 */
@Repository
public class SuivisDuMoisJpa implements SuivisDuMois {

    private final FacturationDesUsagersRepositories.SuivisDeLaPeriodeRepository episodes;
    private final CalendrierDesEtablissements calendrier;

    public SuivisDuMoisJpa(FacturationDesUsagersRepositories.SuivisDeLaPeriodeRepository episodes,
                           CalendrierDesEtablissements calendrier) {
        this.episodes = episodes;
        this.calendrier = calendrier;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SuiviDuMois> lire(IdentifiantEtablissement etablissement, MoisDeFacturation mois) {
        ZoneId zone = calendrier.horlogeDe(etablissement).getZone();
        Instant debut = mois.premierJour().atStartOfDay(zone).toInstant();
        Instant fin = mois.premierJour().plusMonths(1).atStartOfDay(zone).toInstant();
        return episodes.ouvertsPendant(etablissement.code(), debut, fin).stream()
                .map(episode -> suivi(episode, zone)).toList();
    }

    private static SuiviDuMois suivi(EpisodeSuiviJpa episode, ZoneId zone) {
        return new SuiviDuMois(episode.getId(), new IdentifiantUsager(episode.getUsagerId()),
                jour(episode.getActiveA(), zone),
                episode.getClotureA() == null ? null : jour(episode.getClotureA(), zone),
                suspensions(episode.getTransitions(), zone));
    }

    /* Une suspension s'ouvre à une transition vers SUSPENDU et se referme à la réactivation suivante. */
    static List<PeriodeSuspendue> suspensions(List<TransitionSuiviJpa> transitions, ZoneId zone) {
        List<PeriodeSuspendue> periodes = new ArrayList<>();
        LocalDate suspenduLe = null;
        for (TransitionSuiviJpa transition : transitions.stream()
                .sorted(Comparator.comparing(TransitionSuiviJpa::getSurvenueA)).toList()) {
            if (transition.getEtat() == EtatSuivi.SUSPENDU && suspenduLe == null) {
                suspenduLe = jour(transition.getSurvenueA(), zone);
            } else if (transition.getEtat() == EtatSuivi.ACTIF && suspenduLe != null) {
                periodes.add(new PeriodeSuspendue(suspenduLe, jour(transition.getSurvenueA(), zone)));
                suspenduLe = null;
            }
        }
        if (suspenduLe != null) {
            periodes.add(new PeriodeSuspendue(suspenduLe, null));
        }
        return periodes;
    }

    private static LocalDate jour(Instant instant, ZoneId zone) {
        return instant.atZone(zone).toLocalDate();
    }
}
