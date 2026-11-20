package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.util.Optional;

/**
 * Lire une occurrence planifiée et ce qui en a été rendu, puis confirmer le service (critères 7.1 à 7.3 et
 * 7.6 du Devis, ADR-0043) : par l'intervenant assigné, ou saisi a posteriori par l'administration, selon
 * ce que l'établissement offre et ce que les rôles de la personne permettent.
 *
 * <p>Un service rendu, même en partie, sur une intervention qui découle d'une demande constate la
 * première intervention de cette demande (critère 2.3).
 */
public class ConfirmerLesServicesRendus {

    private final AccesAuxServicesRendus acces;
    private final MecanismesDeConfirmation mecanismes;
    private final ConstatsSaisis constats;
    private final PresentationDeLOccurrence presentation;

    public ConfirmerLesServicesRendus(SourcesDesServicesRendus sources) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.mecanismes = MecanismesDeConfirmation.livres();
        this.constats = new ConstatsSaisis(acces);
        this.presentation = new PresentationDeLOccurrence(acces, mecanismes);
    }

    @Journalise(ActeJournalise.CONSULTER_UN_SERVICE_RENDU)
    public VueOccurrence consulter(ContexteAutorisation contexte, String occurrence) {
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        return presentation.vue(contexte, acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONSULTER));
    }

    /** Confirme le service d'une occurrence, une fois; le corriger ensuite, c'est proposer une version. */
    @Journalise(ActeJournalise.CONFIRMER_UN_SERVICE_RENDU)
    public VueOccurrence confirmer(ContexteAutorisation contexte, String occurrence, CommandeConstat commande) {
        if (commande == null || commande.mode() == null) {
            throw new RegleMetierViolee("Choisissez le mécanisme de confirmation.");
        }
        OccurrencePrevue prevue = acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.SAISIR);
        mecanismes.exiger(commande.mode(), contexte, prevue, acces, acces.regles(contexte));
        prevue.exigerActive();
        if (acces.sources().services().deLOccurrence(contexte, prevue.identifiant()).isPresent()) {
            throw new RegleMetierViolee("Ce service est déjà confirmé : proposez plutôt une correction.");
        }
        ConstatDuService constat = constats.constat(contexte, prevue, commande);
        ServiceRendu service = ServiceRendu.confirmer(new ServiceRendu.Entete(acces.nouvelIdentifiant(),
                        contexte.etablissement(), prevue.identifiant(), prevue.intervention(), prevue.equipe(),
                        prevue.usager()),
                new VersionDuServiceRendu(acces.nouvelIdentifiant(), 1, constat, constats.signature(contexte, commande),
                        Optional.empty()));
        acces.sources().services().confirmer(service);
        constaterLaPremiereIntervention(acces, contexte, prevue, constat);
        return presentation.vue(contexte, prevue);
    }

    /** Signale la première intervention à la demande d'où découle l'intervention, si le service a été rendu. */
    static void constaterLaPremiereIntervention(AccesAuxServicesRendus acces, ContexteAutorisation contexte,
                                                OccurrencePrevue prevue, ConstatDuService constat) {
        prevue.demande().ifPresent(demande -> constat.realisation().map(Realisation::periode)
                .ifPresent(periode -> acces.sources().ailleurs().premieresInterventions()
                        .constater(contexte, demande, periode.debut())));
    }
}
