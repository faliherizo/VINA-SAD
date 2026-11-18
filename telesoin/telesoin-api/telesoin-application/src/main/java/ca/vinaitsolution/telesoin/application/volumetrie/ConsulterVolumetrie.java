package ca.vinaitsolution.telesoin.application.volumetrie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.alerte.DepotAlertes;
import ca.vinaitsolution.telesoin.domain.parc.DepotParc;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;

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

    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotAlertes depotAlertes;
    private final DepotParc depotParc;

    public ConsulterVolumetrie(DepotEpisodesSuivi depotEpisodes, DepotAlertes depotAlertes,
                               DepotParc depotParc) {
        this.depotEpisodes = depotEpisodes;
        this.depotAlertes = depotAlertes;
        this.depotParc = depotParc;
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

        // Volumétrie de l'établissement (section 12 de l'avis) : des agrégats, aucun usager nommé.
        DepotAlertes.CompteursAlertes alertes = depotAlertes.compteurs(contexte,
                PorteeDeLecture.toutLEtablissement());
        DepotParc.CompteursParc parc = depotParc.compteurs(contexte);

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
                parc.enDefautOuPerdus(),
                true);
    }
}
