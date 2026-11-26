package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationTenue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConsultationsTenues;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotLiensDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Relier une occurrence planifiée aux consultations consignées qui l'ont réalisée (critère 5.8 du Devis, ADR-0076) :
 * une téléconsultation ou une visite planifiée se suit jusqu'à la consultation inscrite au dossier de santé. L'écran du
 * service rendu propose les consultations de l'usager réalisées le jour de l'occurrence; on en relie une ou plusieurs.
 */
public class RelierLesConsultations {

    private final AccesAuxServicesRendus acces;
    private final ConsultationsTenues consultations;
    private final DepotLiensDeConsultation liens;

    public RelierLesConsultations(SourcesDesServicesRendus sources, ConsultationsTenues consultations,
                                  DepotLiensDeConsultation liens) {
        this.acces = new AccesAuxServicesRendus(sources);
        this.consultations = consultations;
        this.liens = liens;
    }

    /** Une consultation, telle que l'écran la montre; l'heure est locale à l'établissement. */
    public record VueConsultationTenue(String consultation, String realiseeA, String motif, String auteur) {
    }

    /** Les consultations reliées à l'occurrence, et celles du jour avec son usager qui pourraient l'être. */
    public record VueConsultationsDeLOccurrence(String occurrence, List<VueConsultationTenue> reliees,
                                                List<VueConsultationTenue> candidates) {
    }

    @Journalise(ActeJournalise.CONSULTER_UN_SERVICE_RENDU)
    public VueConsultationsDeLOccurrence consultations(ContexteAutorisation contexte, String occurrence) {
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        return vue(contexte, acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONSULTER));
    }

    @Journalise(ActeJournalise.RELIER_UNE_CONSULTATION_A_UNE_OCCURRENCE)
    public VueConsultationsDeLOccurrence relier(ContexteAutorisation contexte, String occurrence, UUID consultation) {
        AccesAuxServicesRendus.exigerLaConsultation(contexte);
        OccurrencePrevue prevue = acces.occurrence(contexte, occurrence, AccesAuxServicesRendus.CONFIRMER);
        ZoneId fuseau = acces.fuseau(contexte);
        ConsultationTenue tenue = duJour(contexte, prevue, fuseau).stream()
                .filter(candidate -> candidate.consultation().equals(consultation)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.application.servicerendu.consultation-ete-tenue-avec-usager-jour",
                        "Cette consultation n'a pas été tenue avec l'usager le jour "
                        + "de l'occurrence."));
        LienDeConsultation.exigerCompatible(prevue, tenue, tenue.realiseeA().atZone(fuseau).toLocalDate());
        boolean dejaReliee = liens.deLOccurrence(contexte, prevue.identifiant()).stream()
                .anyMatch(lien -> lien.consultation().equals(consultation));
        if (!dejaReliee) {
            liens.lier(new LienDeConsultation(prevue.identifiant(), consultation, contexte.etablissement(),
                    contexte.identifiantUtilisateur(), acces.horloge(contexte).instant()));
        }
        return vue(contexte, prevue);
    }

    private VueConsultationsDeLOccurrence vue(ContexteAutorisation contexte, OccurrencePrevue prevue) {
        ZoneId fuseau = acces.fuseau(contexte);
        Set<UUID> reliees = liens.deLOccurrence(contexte, prevue.identifiant()).stream()
                .map(LienDeConsultation::consultation).collect(Collectors.toSet());
        List<ConsultationTenue> duJour = duJour(contexte, prevue, fuseau);
        return new VueConsultationsDeLOccurrence(prevue.identifiant().toString(),
                duJour.stream().filter(une -> reliees.contains(une.consultation())).map(une -> vue(une, fuseau))
                        .toList(),
                duJour.stream().filter(une -> !reliees.contains(une.consultation())).map(une -> vue(une, fuseau))
                        .toList());
    }

    /** Les consultations de l'usager de l'occurrence, le jour de l'occurrence; aucune sans usager. */
    private List<ConsultationTenue> duJour(ContexteAutorisation contexte, OccurrencePrevue prevue, ZoneId fuseau) {
        return prevue.usager().map(usager -> consultations.deLUsager(contexte, usager, new Intervalle(
                prevue.jour().atStartOfDay(fuseau).toInstant(),
                prevue.jour().plusDays(1).atStartOfDay(fuseau).toInstant()))).orElse(List.of());
    }

    private static VueConsultationTenue vue(ConsultationTenue consultation, ZoneId fuseau) {
        return new VueConsultationTenue(consultation.consultation().toString(),
                consultation.realiseeA().atZone(fuseau).toLocalDateTime().toString(), consultation.motif(),
                consultation.auteur());
    }
}
