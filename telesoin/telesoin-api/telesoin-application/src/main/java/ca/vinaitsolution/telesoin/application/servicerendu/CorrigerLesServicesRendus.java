package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.servicerendu.AccesAuxServicesRendus.Suivi;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueCorrection;
import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Corriger un service rendu, et décider des corrections (critère 7.5 du Devis, ADR-0043). Corriger, c'est
 * ajouter une version, motivée, par un mécanisme de confirmation permis à la personne (critère 7.6); elle
 * attend l'approbation d'une autre personne qui en a la permission. Rien ne se réécrit : chaque version et
 * chaque décision restent, et le journal les consigne.
 */
public class CorrigerLesServicesRendus {

    private final AccesAuxServicesRendus acces;
    private final MecanismesDeConfirmation mecanismes;
    private final ConstatsSaisis constats;
    private final PresentationDeLOccurrence presentation;

    public CorrigerLesServicesRendus(SourcesDesServicesRendus sources) {
        this(sources, MecanismesDeConfirmation.livres());
    }

    /** Avec les six mécanismes, dont ceux à preuve (ADR-0103), pour que l'occurrence montre les mêmes partout. */
    public CorrigerLesServicesRendus(SourcesDesServicesRendus sources, OutilsDesPreuves outils) {
        this(sources, MecanismesDeConfirmation.livres(outils));
    }

    private CorrigerLesServicesRendus(SourcesDesServicesRendus sources, MecanismesDeConfirmation mecanismes) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.mecanismes = mecanismes;
        this.constats = new ConstatsSaisis(acces);
        this.presentation = new PresentationDeLOccurrence(acces, mecanismes);
    }

    /** Ce qui change, et pourquoi. */
    public record CommandeCorrection(CommandeConstat constat, String motif) {
    }

    /** Approuver, ou refuser avec un motif. */
    public record CommandeDecision(Boolean approuver, String motif) {
    }

    @Journalise(ActeJournalise.PROPOSER_UNE_CORRECTION_DE_SERVICE)
    public VueOccurrence proposer(ContexteAutorisation contexte, String serviceRendu, CommandeCorrection commande) {
        AccesAuxServicesRendus.exigerLaProposition(contexte);
        if (commande == null || commande.constat() == null || commande.constat().mode() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.choisissez-mecanisme-lequel-vous-corrigez",
                    "Choisissez le mécanisme par lequel vous corrigez.");
        }
        if (commande.constat().mode().exigeUnePreuve()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.correction-sans-preuve", "Une correction se propose "
                    + "par l'intervenant, la saisie administrative ou le partenaire : la signature, la position et "
                    + "l'appel attestent la confirmation, pas sa correction.");
        }
        Suivi suivi = acces.suivi(contexte, serviceRendu, AccesAuxServicesRendus.SAISIR);
        mecanismes.exiger(commande.constat().mode(), contexte, suivi.prevue(), acces, acces.regles(contexte));
        ConstatDuService constat = constats.constat(contexte, suivi.prevue(), commande.constat());
        VersionDuServiceRendu correction = suivi.service().proposer(acces.nouvelIdentifiant(), constat,
                constats.signature(contexte, commande.constat(), Optional.empty()), commande.motif());
        acces.sources().services().ajouter(suivi.service(), correction);
        return presentation.vue(contexte, suivi.prevue());
    }

    /** Approuve ou refuse la correction en attente; une approbation la fait valoir. */
    @Journalise(ActeJournalise.DECIDER_D_UNE_CORRECTION_DE_SERVICE)
    public VueOccurrence decider(ContexteAutorisation contexte, String serviceRendu, int numero,
                                 CommandeDecision commande) {
        AccesAuxServicesRendus.exigerLApprobation(contexte);
        Suivi suivi = acces.suivi(contexte, serviceRendu, AccesAuxServicesRendus.APPROUVER);
        if (commande == null || commande.approuver() == null) {
            throw new RegleMetierViolee("refus.application.servicerendu.dites-si-vous-approuvez-refusez-correction",
                    "Dites si vous approuvez ou refusez la correction.");
        }
        DecisionSurCorrection decision = suivi.service().decider(acces.nouvelIdentifiant(), numero,
                commande.approuver(), contexte.identifiantUtilisateur(), acces.maintenant(contexte), commande.motif());
        acces.sources().services().ajouter(suivi.service(), decision);
        if (decision.approuvee()) {
            ConfirmerLesServicesRendus.constaterLaPremiereIntervention(acces, contexte, suivi.prevue(),
                    suivi.service().enVigueur().constat());
        }
        return presentation.vue(contexte, suivi.prevue());
    }

    /** Les corrections qui attendent une décision, sur les occurrences des équipes de sa portée. */
    @Journalise(ActeJournalise.CONSULTER_LES_CORRECTIONS_A_APPROUVER)
    public List<VueCorrection> aApprouver(ContexteAutorisation contexte) {
        AccesAuxServicesRendus.exigerLApprobation(contexte);
        List<Suivi> suivis = acces.sources().services().aCorrectionEnAttente(contexte).stream()
                .map(service -> prevue(contexte, service).map(prevue -> new Suivi(service, prevue)))
                .flatMap(Optional::stream)
                .sorted(Comparator.comparing((Suivi suivi) -> suivi.prevue().periode().debut()))
                .toList();
        LectureDesServicesRendus lecture = LectureDesServicesRendus.pour(acces, contexte,
                suivis.stream().map(Suivi::prevue).toList());
        return suivis.stream().map(suivi -> {
            ServiceRendu service = suivi.service();
            VersionDuServiceRendu proposee = service.correctionEnAttente().orElseThrow();
            return new VueCorrection(service.identifiant().toString(), suivi.prevue().identifiant().toString(),
                    suivi.prevue().jour(), lecture.usager(suivi.prevue()), lecture.equipe(suivi.prevue()),
                    lecture.version(service, service.enVigueur()), lecture.version(service, proposee),
                    !proposee.signature().auteur().equals(contexte.identifiantUtilisateur()));
        }).toList();
    }

    private Optional<OccurrencePrevue> prevue(ContexteAutorisation contexte, ServiceRendu service) {
        return acces.visible(contexte, service.entete().occurrence(), AccesAuxServicesRendus.APPROUVER);
    }
}
