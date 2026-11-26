package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import java.time.Clock;

/**
 * Cycle de vie d'un épisode de suivi : suspension, réactivation, clôture motivée.
 *
 * <p>Complète l'inscription, qui n'ouvrait le suivi sans jamais permettre de le fermer. Les onze
 * états de la section 17.4 de l'avis existaient dans le domaine mais n'étaient atteignables par
 * aucun chemin : cet écart rendait impossibles les questions 10 et 11 — identifier les usagers ayant
 * interrompu leur suivi et documenter le motif.
 *
 * <p>La <strong>suspension</strong> n'est pas une clôture douce. Elle laisse l'épisode ouvert et
 * arrête les échéances : sans elle, une hospitalisation de dix jours dégraderait le taux de
 * transmission de l'usager et fausserait l'évaluation.
 */
public class GererEpisodeSuivi {

    private final DepotEpisodesSuivi depotEpisodes;
    private final Clock horloge;

    public GererEpisodeSuivi(DepotEpisodesSuivi depotEpisodes, Clock horloge) {
        this.depotEpisodes = depotEpisodes;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.SUSPENDRE_SUIVI)
    public void suspendre(ContexteAutorisation contexte, IdentifiantUsager usager, String motif) {
        EpisodeSuivi episode = charger(contexte, usager);
        episode.suspendre(motif, contexte.identifiantUtilisateur(), horloge.instant());
        depotEpisodes.enregistrer(episode);
    }

    @Journalise(ActeJournalise.REACTIVER_SUIVI)
    public void reactiver(ContexteAutorisation contexte, IdentifiantUsager usager) {
        EpisodeSuivi episode = charger(contexte, usager);
        episode.reactiver(contexte.identifiantUtilisateur(), horloge.instant());
        depotEpisodes.enregistrer(episode);
    }

    /**
     * Clôture avec un motif codifié parmi les états terminaux de la section 17.4 — jamais une note
     * libre seule, qui ne se compte pas et ne s'analyse pas.
     */
    @Journalise(ActeJournalise.CLORE_SUIVI)
    public void clore(ContexteAutorisation contexte, IdentifiantUsager usager, EtatSuivi motif,
                      String note) {
        EpisodeSuivi episode = charger(contexte, usager);
        episode.clore(motif, note, contexte.identifiantUtilisateur(), horloge.instant());
        depotEpisodes.enregistrer(episode);
    }

    private EpisodeSuivi charger(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("telesurveillance.suivis.gerer",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable(
                        "refus.application.suivi.aucun-episode-suivi-ouvert-usager-votre", "Aucun épisode de suivi ouvert pour cet usager dans votre établissement."));
        contexte.exigerMemeEtablissement(episode.etablissement());
        return episode;
    }
}
