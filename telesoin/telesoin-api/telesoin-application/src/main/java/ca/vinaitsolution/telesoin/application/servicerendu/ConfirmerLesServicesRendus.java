package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrenceDuMandat;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.MandatsDesPartenaires;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Lire une occurrence planifiée et ce qui en a été rendu, puis confirmer le service (critères 7.1 à 7.3 et
 * 7.6 du Devis, ADR-0043) : par l'intervenant assigné, ou saisi a posteriori par l'administration, selon
 * ce que l'établissement offre et ce que les rôles de la personne permettent.
 *
 * <p>Un service rendu, même en partie, sur une intervention qui découle d'une demande constate la
 * première intervention de cette demande (critère 2.3).
 */
public class ConfirmerLesServicesRendus {

    static final int JOURS_DU_PARTENAIRE = 31;

    private final AccesAuxServicesRendus acces;
    private final MecanismesDeConfirmation mecanismes;
    private final ConstatsSaisis constats;
    private final PresentationDeLOccurrence presentation;

    public ConfirmerLesServicesRendus(SourcesDesServicesRendus sources) {
        this(sources, MecanismesDeConfirmation.livres());
    }

    /**
     * Avec les six mécanismes : ceux sans preuve, et les trois candidats de la question 7.6 (ADR-0103) — signature de
     * l'usager, géolocalisation, appel de confirmation —, que l'établissement active par ses paramètres.
     */
    public ConfirmerLesServicesRendus(SourcesDesServicesRendus sources, OutilsDesPreuves outils) {
        this(sources, MecanismesDeConfirmation.livres(outils));
    }

    private ConfirmerLesServicesRendus(SourcesDesServicesRendus sources, MecanismesDeConfirmation mecanismes) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.mecanismes = mecanismes;
        this.constats = new ConstatsSaisis(acces);
        this.presentation = new PresentationDeLOccurrence(acces, mecanismes);
    }

    /** L'occurrence et son service rendu; au nom d'un partenaire, seulement si un de ses mandats la couvre. */
    @Journalise(ActeJournalise.CONSULTER_UN_SERVICE_RENDU)
    public VueOccurrence consulter(ContexteAutorisation contexte, String occurrence) {
        if (AccesAuxServicesRendus.agitPourUnPartenaire(contexte)) {
            return presentation.vue(contexte, acces.occurrenceDuPartenaire(contexte, occurrence));
        }
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        return presentation.vue(contexte, acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONSULTER));
    }

    /**
     * Les mécanismes offerts à la personne sur une occurrence de son horaire (ADR-0118) : une liste d'accès, sans
     * rien du dossier — le téléchargement de la tournée qui la lit est, lui, journalisé.
     */
    public List<String> mecanismesOfferts(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        return mecanismes.offerts(contexte, prevue, acces, acces.regles(contexte)).stream()
                .map(ModeDeConfirmation::name).toList();
    }

    /**
     * Confirme le service d'une occurrence, une fois; le corriger ensuite, c'est proposer une version. La preuve du
     * mécanisme, s'il en exige une, est produite — et la signature de l'usager scellée — avant que rien ne soit écrit :
     * un fournisseur de signature injoignable ne laisse aucune confirmation sans sa preuve (ADR-0103).
     */
    @Journalise(ActeJournalise.CONFIRMER_UN_SERVICE_RENDU)
    public VueOccurrence confirmer(ContexteAutorisation contexte, String occurrence, CommandeConstat commande) {
        if (commande == null || commande.mode() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.choisissez-mecanisme-confirmation",
                    "Choisissez le mécanisme de confirmation.");
        }
        OccurrencePrevue prevue = commande.mode() == ModeDeConfirmation.PAR_LE_PARTENAIRE
                ? acces.occurrenceDuPartenaire(contexte, occurrence)
                : acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.SAISIR);
        mecanismes.exiger(commande.mode(), contexte, prevue, acces, acces.regles(contexte));
        prevue.exigerActive();
        if (acces.sources().services().deLOccurrence(contexte, prevue.identifiant()).isPresent()) {
            throw new RegleMetierViolee("refus.application.servicerendu.service-deja-confirme-proposez-plutot-correction",
                    "Ce service est déjà confirmé : proposez plutôt une correction.");
        }
        ConstatDuService constat = constats.constat(contexte, prevue, commande);
        Optional<PreuveDeConfirmation> preuve = mecanismes.preuve(commande.mode(), new DemandeDePreuve(contexte, prevue,
                constat, Optional.ofNullable(commande.preuve()), acces));
        ServiceRendu service = ServiceRendu.confirmer(new ServiceRendu.Entete(acces.nouvelIdentifiant(),
                        contexte.etablissement(), prevue.identifiant(), prevue.intervention(), prevue.equipe(),
                        prevue.usager()),
                new VersionDuServiceRendu(acces.nouvelIdentifiant(), 1, constat, constats.signature(contexte, commande, preuve),
                        Optional.empty()));
        acces.sources().services().confirmer(service);
        constaterLaPremiereIntervention(acces, contexte, prevue, constat);
        return presentation.vue(contexte, prevue);
    }

    /**
     * Les occurrences des {@value #JOURS_DU_PARTENAIRE} derniers jours, jusqu'à maintenant, que couvrent les
     * mandats de la personne au nom de son partenaire (critère 8.5, ADR-0047) : celles à confirmer d'abord.
     */
    @Journalise(ActeJournalise.CONSULTER_UN_SERVICE_RENDU)
    public List<VueOccurrenceDuMandat> occurrencesDuPartenaire(ContexteAutorisation contexte) {
        contexte.exigerPermission("services-rendus.services.confirmer-pour-un-partenaire", Role.ROLE_TS_PARTENAIRE);
        List<MandatsDesPartenaires.MandatConfie> mandats = acces.sources().ailleurs().mandats().deLaPersonne(contexte);
        Instant maintenant = acces.maintenant(contexte);
        Intervalle periode = new Intervalle(maintenant.minus(Duration.ofDays(JOURS_DU_PARTENAIRE)), maintenant);
        List<OccurrencePrevue> prevues = mandats.stream().map(MandatsDesPartenaires.MandatConfie::equipe).distinct()
                .flatMap(equipe -> acces.sources().ailleurs().occurrences().deLEquipe(contexte, equipe, periode).stream())
                .filter(prevue -> !prevue.annulee() && !prevue.periode().debut().isAfter(maintenant))
                .filter(prevue -> mandats.stream().anyMatch(mandat -> mandat.couvre(prevue)))
                .sorted(Comparator.comparing((OccurrencePrevue prevue) -> prevue.periode().debut())).toList();
        Map<UUID, ServiceRendu> confirmes = acces.sources().services().desOccurrences(contexte,
                prevues.stream().map(OccurrencePrevue::identifiant).toList());
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte, prevues);
        return prevues.stream().map(prevue -> new VueOccurrenceDuMandat(prevue.identifiant().toString(), prevue.jour(),
                        lecture.local(prevue.periode().debut()), lecture.usager(prevue), lecture.service(prevue.service()),
                        confirmes.containsKey(prevue.identifiant())))
                .sorted(Comparator.comparing(VueOccurrenceDuMandat::confirmee)).toList();
    }

    /** Signale la première intervention à la demande d'où découle l'intervention, si le service a été rendu. */
    static void constaterLaPremiereIntervention(AccesAuxServicesRendus acces, ContexteAutorisation contexte,
                                                OccurrencePrevue prevue, ConstatDuService constat) {
        prevue.demande().ifPresent(demande -> constat.realisation().map(Realisation::periode)
                .ifPresent(periode -> acces.sources().ailleurs().premieresInterventions()
                        .constater(contexte, demande, periode.debut())));
    }
}
