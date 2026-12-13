package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DeclarationDuTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DemandeDeTypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.EpisodeAClasser;
import ca.vinaitsolution.telesoin.domain.facturationusagers.Geste;
import ca.vinaitsolution.telesoin.domain.facturationusagers.TypeDeSuivi;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * US-630 (ADR-0250) — le type de suivi court terme ou long terme de l'épisode ouvert d'un usager (bordereau, items 11
 * et 12; entra-id.md B.4 point 2) : déduit de sa fin prévue, imposé ou changé avec un motif, et journalisé.
 *
 * <p>Geste de la prise en charge : il exige la même permission que suspendre ou clore le suivi.
 */
public class DeclarerLeTypeDeSuivi {

    private final DepotEpisodesSuivi episodes;
    private final DepotTypesDeSuivi types;
    private final CalendrierDesEtablissements calendrier;

    public DeclarerLeTypeDeSuivi(DepotEpisodesSuivi episodes, DepotTypesDeSuivi types,
                                 CalendrierDesEtablissements calendrier) {
        this.episodes = episodes;
        this.types = types;
        this.calendrier = calendrier;
    }

    public record VueDeDeclaration(String type, LocalDate finPrevue, String motif, String auteur,
                                   Instant decideeLe) {
    }

    /**
     * Le type en vigueur de l'épisode ouvert — long terme tant qu'aucun n'est déclaré — et son historique.
     *
     * @param declare vrai si une déclaration existe; faux, le type est celui par défaut
     */
    public record VueDuTypeDeSuivi(UUID episode, LocalDate debut, String type, boolean declare,
                                   LocalDate finPrevue, List<VueDeDeclaration> historique) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_TYPE_DE_SUIVI)
    public VueDuTypeDeSuivi consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return vue(aClasser(contexte, usager));
    }

    @Journalise(ActeJournalise.DECLARER_LE_TYPE_DE_SUIVI)
    public VueDuTypeDeSuivi declarer(ContexteAutorisation contexte, IdentifiantUsager usager,
                                     DemandeDeTypeDeSuivi demande) {
        EpisodeAClasser episode = aClasser(contexte, usager);
        List<DeclarationDuTypeDeSuivi> historique = types.historique(episode.etablissement(), episode.episode());
        Optional<DeclarationDuTypeDeSuivi> precedente = historique.isEmpty() ? Optional.empty()
                : Optional.of(historique.get(historique.size() - 1));
        types.ajouter(DeclarationDuTypeDeSuivi.declarer(episode, precedente, demande,
                new Geste(contexte.identifiantUtilisateur(),
                        calendrier.horlogeDe(episode.etablissement()).instant())));
        return vue(episode);
    }

    private EpisodeAClasser aClasser(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission("prise-en-charge.suivis.gerer", Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
        EpisodeSuivi episode = episodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.suivi.aucun-episode-ouvert-a-classer",
                        "Cet usager n'a pas d'épisode de suivi ouvert dont déclarer le type."));
        contexte.exigerMemeEtablissement(episode.etablissement());
        LocalDate debut = LocalDate.ofInstant(episode.activeA(),
                calendrier.horlogeDe(episode.etablissement()).getZone());
        return new EpisodeAClasser(episode.identifiant(), episode.etablissement(), debut);
    }

    private VueDuTypeDeSuivi vue(EpisodeAClasser episode) {
        List<VueDeDeclaration> historique = types.historique(episode.etablissement(), episode.episode()).stream()
                .map(declaration -> new VueDeDeclaration(declaration.type().name(), declaration.finPrevue(),
                        declaration.motif(), declaration.auteur(), declaration.decideeLe()))
                .toList();
        if (historique.isEmpty()) {
            return new VueDuTypeDeSuivi(episode.episode(), episode.debut(), TypeDeSuivi.LONG_TERME.name(), false,
                    null, historique);
        }
        VueDeDeclaration enVigueur = historique.get(historique.size() - 1);
        return new VueDuTypeDeSuivi(episode.episode(), episode.debut(), enVigueur.type(), true,
                enVigueur.finPrevue(), historique);
    }
}
