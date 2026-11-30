package ca.vinaitsolution.telesoin.application.volumetrie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import java.util.Optional;

/**
 * Compteurs de volumétrie en temps réel, exigés par la section 12 de l'avis.
 *
 * <p>Cette section se lit comme une clause contractuelle mais constitue en réalité une
 * <strong>exigence fonctionnelle</strong> : « la plateforme devra être en mesure d'identifier en
 * temps réel le nombre d'usagers uniques recrutés, d'usagers actifs simultanément… ». Ce sont les
 * chiffres que l'Établissement suivra chaque semaine pendant les quatorze mois d'évaluation.
 *
 * <p>Les six compteurs exigés sont désormais complets : usagers uniques recrutés, usagers actifs
 * simultanément, et — depuis la mise en place du parc — appareils actifs, de réserve, réattribués et
 * indisponibles. Seul le décompte des licences d'intervenants reste hors périmètre : il dépendra du
 * modèle contractuel retenu, que l'avis n'arrête pas.
 */
public class ConsulterVolumetrie {

    private static final CompteursFacultatifs.Alertes AUCUNE_ALERTE = new CompteursFacultatifs.Alertes(0, 0);
    private static final CompteursFacultatifs.Parc AUCUN_APPAREIL = new CompteursFacultatifs.Parc(0, 0, 0, 0, 0);

    private final DepotEpisodesSuivi depotEpisodes;
    private final CompteursFacultatifs facultatifs;

    public ConsulterVolumetrie(DepotEpisodesSuivi depotEpisodes, CompteursFacultatifs facultatifs) {
        this.depotEpisodes = depotEpisodes;
        this.facultatifs = facultatifs;
    }

    public record Volumetrie(long usagersUniquesRecrutes, long usagersActifsSimultanement,
                             long suivisSuspendus, long suivisTermines, long suivisInterrompus,
                             long alertesOuvertes, long alertesPrioritaires,
                             long appareilsTotal, long appareilsActifs, long appareilsEnReserve,
                             long appareilsReattribues, long appareilsIndisponibles,
                             boolean compteursDeParcDisponibles) {
    }

    @Journalise(ActeJournalise.CONSULTER_VOLUMETRIE)
    public Volumetrie executer(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.volumetrie.consulter",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_EXTRACTION);

        long termines = depotEpisodes.compterSuivisDansLEtat(contexte, EtatSuivi.TERMINE_COMME_PREVU);
        long interrompus = 0;
        for (EtatSuivi etat : EtatSuivi.values()) {
            if (etat.estInterruption()) {
                interrompus += depotEpisodes.compterSuivisDansLEtat(contexte, etat);
            }
        }

        // Volumétrie de l'établissement (section 12 de l'avis) : des agrégats, aucun usager nommé. Alertes et parc
        // n'existent que si leur module est offert (ADR-0166).
        CompteursFacultatifs.Alertes alertes = facultatifs.alertes(contexte).orElse(AUCUNE_ALERTE);
        Optional<CompteursFacultatifs.Parc> lu = facultatifs.parc(contexte);
        CompteursFacultatifs.Parc parc = lu.orElse(AUCUN_APPAREIL);

        return new Volumetrie(
                depotEpisodes.compterUsagersUniques(contexte),
                depotEpisodes.compterSuivisDansLEtat(contexte, EtatSuivi.ACTIF),
                depotEpisodes.compterSuivisDansLEtat(contexte, EtatSuivi.SUSPENDU),
                termines,
                interrompus,
                alertes.ouvertes(),
                alertes.prioritaires(),
                parc.total(),
                parc.actifs(),
                parc.enReserve(),
                parc.reattributions(),
                parc.indisponibles(),
                lu.isPresent());
    }
}
