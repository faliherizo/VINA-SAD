package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * L'épisode de suivi dans le transfert du suivi d'un usager (critère 5.12, ADR-0058).
 *
 * <p>Un épisode est tenu par une équipe, non par une personne : un transfert entre deux intervenants de la même
 * équipe ne le touche pas. Si l'intervenant qui reçoit n'est pas de l'équipe responsable, l'épisode passe à son
 * équipe — sans quoi il ne verrait pas le suivi qu'on lui confie. Il ne passe que si cette équipe est sans
 * ambiguïté : membre d'aucune équipe active, ou de plusieurs, l'épisode reste en place, et le transfert dit
 * pourquoi.
 *
 * <p>Sous la permission {@code prise-en-charge.suivis.reattribuer}, que tient le pilotage clinique, qui organise
 * les équipes et transfère les charges.
 */
public class ConfierLesSuivis {

    private static final String REATTRIBUER = "prise-en-charge.suivis.reattribuer";
    static final int MOTIF_MAXIMUM = 900;

    private final DepotEpisodesSuivi episodes;
    private final DepotOrganisation organisation;
    private final Clock horloge;

    public ConfierLesSuivis(DepotEpisodesSuivi episodes, DepotOrganisation organisation, Clock horloge) {
        this.episodes = episodes;
        this.organisation = organisation;
        this.horloge = horloge;
    }

    /** L'épisode ouvert de l'usager à confier, l'équipe qui le recevrait et, s'il reste en place, pourquoi. */
    public record SuiviAConfier(UUID episode, IdentifiantUsager usager, String equipe, Optional<String> empechement) {
    }

    /** Vrai si la personne réattribue les suivis d'une équipe à une autre. */
    public boolean estPermis(ContexteAutorisation contexte) {
        return contexte.possedePermission(REATTRIBUER, Role.ROLE_TS_PILOTAGE);
    }

    /**
     * L'épisode ouvert de l'usager, s'il doit changer d'équipe pour suivre l'intervenant qui reçoit; aucun si
     * l'usager n'a pas d'épisode ouvert, ou si son équipe compte déjà l'intervenant qui reçoit.
     */
    public Optional<SuiviAConfier> aConfier(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            String entrant) {
        contexte.exigerPermission(REATTRIBUER, Role.ROLE_TS_PILOTAGE);
        Optional<EpisodeSuivi> ouvert = episodes.episodeOuvertDe(contexte, usager);
        if (ouvert.isEmpty()) {
            return Optional.empty();
        }
        EpisodeSuivi episode = ouvert.get();
        List<Equipe> equipesDeLEntrant = organisation.equipesDe(contexte, entrant).stream()
                .filter(Equipe::estActive).toList();
        boolean dejaSuivi = episode.equipeResponsable().map(equipe -> equipesDeLEntrant.stream()
                .anyMatch(sienne -> sienne.identifiant().equals(equipe))).orElse(true);
        if (dejaSuivi) {
            return Optional.empty();
        }
        if (equipesDeLEntrant.size() == 1) {
            return Optional.of(new SuiviAConfier(episode.identifiant(), usager, equipesDeLEntrant.get(0).libelle(),
                    Optional.empty()));
        }
        String raison = empechement(equipesDeLEntrant).getMessage();
        return Optional.of(new SuiviAConfier(episode.identifiant(), usager, "équipe à choisir", Optional.of(raison)));
    }

    /** Passe l'épisode ouvert de l'usager à l'équipe de l'intervenant qui reçoit, avec ce motif à son historique. */
    @Journalise(ActeJournalise.REATTRIBUER_SUIVI)
    public void confier(ContexteAutorisation contexte, IdentifiantUsager usager, String entrant, String motif) {
        SuiviAConfier aConfier = aConfier(contexte, usager, entrant)
                .orElseThrow(() -> new RegleMetierViolee("refus.application.suivi.suivi-changer-equipe",
                        "Ce suivi n'a pas à changer d'équipe."));
        List<Equipe> equipesDeLEntrant = organisation.equipesDe(contexte, entrant).stream()
                .filter(Equipe::estActive).toList();
        if (aConfier.empechement().isPresent()) {
            throw empechement(equipesDeLEntrant);
        }
        EpisodeSuivi episode = episodes.episodeOuvertDe(contexte, usager).orElseThrow();
        IdentifiantEquipe equipe = equipesDeLEntrant.get(0).identifiant();
        episode.reattribuer(equipe, borne(motif), contexte.identifiantUtilisateur(), horloge.instant());
        episodes.enregistrer(episode);
    }

    /**
     * Transfère l'épisode ouvert de l'usager à une autre équipe active de l'établissement, nommée directement
     * (FONC-P10, ADR-0119) : quand le suivi change d'équipe sans qu'un intervenant le porte — déménagement de
     * l'usager, réorganisation des territoires. Le motif est exigé et entre à l'historique de l'épisode.
     */
    @Journalise(ActeJournalise.REATTRIBUER_SUIVI)
    public void transferer(ContexteAutorisation contexte, IdentifiantUsager usager, IdentifiantEquipe vers,
                           String motif) {
        contexte.exigerPermission(REATTRIBUER, Role.ROLE_TS_PILOTAGE);
        if (motif == null || motif.isBlank()) {
            throw new RegleMetierViolee("refus.application.suivi.dites-pourquoi-suivi-change-equipe",
                    "Dites pourquoi le suivi change d'équipe.");
        }
        EpisodeSuivi episode = episodes.episodeOuvertDe(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.suivi.aucun-episode-suivi-ouvert-usager",
                        "Aucun épisode de suivi ouvert pour cet usager."));
        Equipe equipe = organisation.equipe(contexte, vers).filter(Equipe::estActive)
                .filter(trouvee -> trouvee.etablissement().equals(contexte.etablissement()))
                .orElseThrow(() -> new RegleMetierViolee("refus.application.suivi.choisissez-equipe-active-votre-etablissement",
                        "Choisissez une équipe active de votre établissement."));
        if (episode.equipeResponsable().filter(equipe.identifiant()::equals).isPresent()) {
            throw new RegleMetierViolee("refus.application.suivi.suivi-deja-tenu-equipe",
                    "Ce suivi est déjà tenu par cette équipe.");
        }
        episode.reattribuer(equipe.identifiant(), borne(motif.strip()), contexte.identifiantUtilisateur(),
                horloge.instant());
        episodes.enregistrer(episode);
    }

    /** La note d'une transition garde mille caractères : le motif du transfert y entre, au besoin abrégé. */
    /** Pourquoi le suivi reste à son équipe : l'intervenant qui reçoit n'en a aucune active, ou en a plusieurs. */
    private static RegleMetierViolee empechement(List<Equipe> equipesDeLEntrant) {
        if (equipesDeLEntrant.isEmpty()) {
            return new RegleMetierViolee("refus.application.suivi.intervenant-qui-recoit-sans-equipe-active",
                    "L'intervenant qui reçoit n'est membre d'aucune équipe active : le suivi reste à son équipe.");
        }
        return new RegleMetierViolee("refus.application.suivi.intervenant-qui-recoit-de-plusieurs-equipes",
                "L'intervenant qui reçoit est membre de plusieurs équipes : le suivi reste à son équipe, à "
                        + "réattribuer à celle que vous choisirez.");
    }

    private static String borne(String motif) {
        if (motif == null || motif.length() <= MOTIF_MAXIMUM) {
            return motif;
        }
        return motif.substring(0, MOTIF_MAXIMUM - 1) + "…";
    }
}
