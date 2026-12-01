package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.interpretation.ConsentementALAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotConsentementsDAideAutomatisee;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Consultation et enregistrement de la décision d'un usager sur l'aide automatisée.
 *
 * <p>Deux personnes peuvent la consigner : celle qui suit l'usager, et l'usager lui-même depuis son
 * espace. Un proche aidant ne le peut pas, quel que soit son consentement d'accès : consentir à un
 * traitement de ses propres renseignements de santé n'est pas un acte qui se délègue par un accès au
 * dossier.
 */
public class GererLeConsentementALAide {

    private final DepotConsentementsDAideAutomatisee depot;
    private final DepotEpisodesSuivi depotEpisodes;
    private final RedacteurSousAutorisation interprete;
    private final Clock horloge;

    public GererLeConsentementALAide(DepotConsentementsDAideAutomatisee depot,
                                     DepotEpisodesSuivi depotEpisodes,
                                     RedacteurSousAutorisation interprete, Clock horloge) {
        this.depot = depot;
        this.depotEpisodes = depotEpisodes;
        this.interprete = interprete;
        this.horloge = horloge;
    }

    /**
     * État de la décision, tel que l'écran doit le présenter.
     *
     * <p>{@code sollicite} distingue « jamais demandé » de « refusé » : le premier appelle une
     * question à poser, le second appelle qu'on n'y revienne pas.
     *
     * <p>{@code empechementDeLAutorisationIa} dit pourquoi un modèle ne peut pas rédiger ici (aucune
     * autorisation, retirée, expirée — FONC-S13); absent, rien ne l'empêche. L'écran doit le dire tel
     * quel : « refusé par la personne » serait faux, et pousserait à la solliciter de nouveau.
     */
    public record Decision(String usager, boolean sollicite, boolean accorde,
                           boolean autoriseLeRedacteurDistant, Instant decideA, String recueilliPar,
                           String note, String redacteurConfigure, boolean redacteurTransmetHorsDuParc,
                           boolean redacteurFondeSurUnModele, String empechementDeLAutorisationIa,
                           boolean lectureActuellementPossible) {
    }

    public record Commande(IdentifiantUsager usager, boolean accorde,
                           boolean autoriseLeRedacteurDistant, String note) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_CONSENTEMENTS)
    public Decision consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exigerLeTitre(contexte, usager);
        return versDecision(contexte.etablissement(), usager, depot.pour(contexte, usager));
    }

    @Journalise(ActeJournalise.ACCORDER_CONSENTEMENT)
    public Decision decider(ContexteAutorisation contexte, Commande commande) {
        exigerLeTitre(contexte, commande.usager());

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, commande.usager())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interpretation.aucun-suivi-cours-personne",
                        "Aucun suivi en cours pour cette personne."));
        contexte.exigerMemeEtablissement(episode.etablissement());

        ConsentementALAideAutomatisee decision = new ConsentementALAideAutomatisee(
                commande.usager(), episode.etablissement(), commande.accorde(),
                commande.autoriseLeRedacteurDistant(), horloge.instant(),
                contexte.identifiantUtilisateur(), commande.note());
        depot.enregistrer(decision);
        return versDecision(episode.etablissement(), commande.usager(), Optional.of(decision));
    }

    private void exigerLeTitre(ContexteAutorisation contexte, IdentifiantUsager usager) {
        boolean estLUsagerLuiMeme = contexte.possede(Role.ROLE_TS_USAGER)
                && contexte.identifiantUtilisateur().equals(usager.toString());
        if (estLUsagerLuiMeme) {
            return;
        }
        contexte.exigerPermission("telesurveillance.consentement-aide.gerer",
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_INSCRIPTION);
    }

    private Decision versDecision(IdentifiantEtablissement etablissement, IdentifiantUsager usager,
                                  Optional<ConsentementALAideAutomatisee> consignee) {
        boolean transmet = interprete.transmetHorsDuParc(etablissement);
        boolean modele = interprete.estFondeSurUnModele(etablissement);
        String empechement = interprete.empechementPour(etablissement).orElse(null);
        return consignee
                .map(decision -> new Decision(usager.toString(), true, decision.accorde(),
                        decision.autoriseLeRedacteurDistant(), decision.decideA(),
                        decision.recueilliPar(), decision.note(), interprete.signature(etablissement), transmet,
                        modele, empechement, empechement == null && decision.autorise(transmet)))
                .orElseGet(() -> new Decision(usager.toString(), false, false, false, null, null,
                        null, interprete.signature(etablissement), transmet, modele, empechement, false));
    }
}
