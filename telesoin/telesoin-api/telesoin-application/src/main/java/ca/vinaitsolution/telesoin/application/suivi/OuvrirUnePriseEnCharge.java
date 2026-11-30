package ca.vinaitsolution.telesoin.application.suivi;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.DepotOrganisation;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.InscriptionsDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.UsagerInscrit;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.OuvertureEpisode;
import java.time.Clock;
import java.util.UUID;

/**
 * Ouvrir la prise en charge d'un usager par une équipe (ADR-0166) : un épisode de suivi sans protocole.
 *
 * <p>C'est elle qui fonde la portée d'équipe du dossier — notes, plans, signatures, pièces jointes — dans un
 * établissement sans télésurveillance, que l'addenda no 1 retire du périmètre. L'inscription à un télésuivi, avec
 * protocole, seuils et occurrences attendues, reste celle de la télésurveillance.
 */
public class OuvrirUnePriseEnCharge {

    private final DepotEpisodesSuivi episodes;
    private final InscriptionsDesUsagers inscriptions;
    private final DepotOrganisation organisation;
    private final Clock horloge;

    public OuvrirUnePriseEnCharge(DepotEpisodesSuivi episodes, InscriptionsDesUsagers inscriptions,
                                  DepotOrganisation organisation, Clock horloge) {
        this.episodes = episodes;
        this.inscriptions = inscriptions;
        this.organisation = organisation;
        this.horloge = horloge;
    }

    @Journalise(ActeJournalise.OUVRIR_UNE_PRISE_EN_CHARGE)
    public UUID executer(ContexteAutorisation contexte, IdentifiantUsager usager, IdentifiantEquipe equipe) {
        contexte.exigerPermission("prise-en-charge.suivis.gerer", Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT);
        UsagerInscrit inscrit = UsagerInscrit.exiger(contexte, usager, inscriptions);
        if (organisation.equipe(contexte, equipe).filter(Equipe::estActive).isEmpty()) {
            throw new RegleMetierViolee("refus.application.suivi.equipe-de-la-prise-en-charge-inactive",
                    "L'équipe de la prise en charge n'existe pas dans l'établissement, ou n'est plus active.");
        }
        if (episodes.episodeOuvertDe(contexte, usager).isPresent()) {
            throw new RegleMetierViolee("refus.application.suivi.prise-en-charge-deja-ouverte",
                    "Cet usager est déjà pris en charge : réattribuez son suivi plutôt que d'en ouvrir un second.");
        }
        EpisodeSuivi episode = EpisodeSuivi.activer(
                OuvertureEpisode.priseEnCharge(inscrit.usager(), inscrit.etablissement(), equipe), horloge.instant(),
                contexte.identifiantUtilisateur());
        episodes.enregistrer(episode);
        return episode.identifiant();
    }
}
