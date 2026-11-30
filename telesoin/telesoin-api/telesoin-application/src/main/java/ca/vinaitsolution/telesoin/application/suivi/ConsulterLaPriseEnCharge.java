package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.consentement.AccesAuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Instant;
import java.util.Optional;

/**
 * La prise en charge en cours d'un usager (ADR-0166) : l'équipe responsable, l'état et la date d'ouverture de son
 * épisode de suivi, avec ou sans télésurveillance. Lue sous la portée du dossier, comme le reste du dossier.
 */
public class ConsulterLaPriseEnCharge {

    private final DepotEpisodesSuivi episodes;
    private final PorteeDuDossier portee;
    private final DepotOrganisation organisation;

    public ConsulterLaPriseEnCharge(DepotEpisodesSuivi episodes, PorteeDuDossier portee,
                                    DepotOrganisation organisation) {
        this.episodes = episodes;
        this.portee = portee;
        this.organisation = organisation;
    }

    /**
     * @param equipe        équipe responsable, ou {@code null} si l'usager relève de tout l'établissement
     * @param libelleEquipe son nom, ou {@code null} sans équipe
     */
    public record VuePriseEnCharge(String episode, String equipe, String libelleEquipe, String libelleEtat,
                                   Instant depuis) {
    }

    @Journalise(ActeJournalise.CONSULTER_LA_PRISE_EN_CHARGE)
    public Optional<VuePriseEnCharge> executer(ContexteAutorisation contexte, IdentifiantUsager usager) {
        portee.exigerLAcces(contexte, usager, AccesAuDossier.Action.CONSULTER);
        return episodes.episodeOuvertDe(contexte, usager).map(episode -> vue(contexte, episode));
    }

    private VuePriseEnCharge vue(ContexteAutorisation contexte, EpisodeSuivi episode) {
        Optional<IdentifiantEquipe> equipe = episode.equipeResponsable();
        return new VuePriseEnCharge(episode.identifiant().toString(),
                equipe.map(IdentifiantEquipe::toString).orElse(null),
                equipe.flatMap(identifiant -> organisation.equipe(contexte, identifiant)).map(Equipe::libelle)
                        .orElse(null),
                episode.etat().libelle(), episode.activeA());
    }
}
