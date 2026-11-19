package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueAgenda;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueEquipe;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueJour;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * L'agenda unifié (critère 5.8 du Devis, ADR-0040) : sur un jour ou une semaine, toutes les occurrences —
 * visites à domicile, appels, téléconsultations, rencontres interprofessionnelles, interventions
 * conjointes, coordination — d'un intervenant ou d'une équipe, dans un même fil, chacune avec son mode.
 *
 * <p>Son agenda, chacun le lit s'il en a la permission; celui d'un collègue ou d'une équipe se lit par la
 * vue d'équipe, dans sa portée. L'agenda d'une équipe montre les interventions qu'elle porte, assignées ou
 * non, et celles où participe l'un de ses membres — une intervention conjointe avec une autre équipe y
 * figure donc. Les occurrences annulées y restent, marquées comme telles.
 */
public class ConsulterLAgenda {

    /** Ce que l'agenda couvre : un jour, ou la semaine (lundi à dimanche) qui contient le jour demandé. */
    public enum Etendue {
        JOUR, SEMAINE
    }

    private final AccesALaPlanification acces;

    public ConsulterLAgenda(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public VueAgenda monAgenda(ContexteAutorisation contexte, Etendue etendue, LocalDate jour) {
        AccesALaPlanification.exigerSonAgenda(contexte);
        Periode periode = periode(contexte, etendue, jour);
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions()
                .deParticipants(contexte, List.of(contexte.identifiantUtilisateur()), periode.intervalle());
        return agenda(contexte, "Mon agenda", periode, occurrences);
    }

    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public VueAgenda agendaDe(ContexteAutorisation contexte, String intervenant, Etendue etendue, LocalDate jour) {
        AccesALaPlanification.exigerLaVueDEquipe(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.EQUIPE);
        Periode periode = periode(contexte, etendue, jour);
        List<OccurrenceDIntervention> occurrences = acces.sources().interventions()
                .deParticipants(contexte, List.of(vise), periode.intervalle());
        return agenda(contexte, "Agenda de " + vise, periode, occurrences);
    }

    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public VueAgenda agendaDeLEquipe(ContexteAutorisation contexte, UUID equipe, Etendue etendue, LocalDate jour) {
        AccesALaPlanification.exigerLaVueDEquipe(contexte);
        Equipe trouvee = acces.equipe(contexte, equipe, AccesALaPlanification.EQUIPE);
        Periode periode = periode(contexte, etendue, jour);
        Map<UUID, OccurrenceDIntervention> occurrences = new LinkedHashMap<>();
        acces.sources().interventions().deLEquipe(contexte, trouvee.identifiant(), periode.intervalle())
                .forEach(occurrence -> occurrences.put(occurrence.identifiant(), occurrence));
        if (!trouvee.membres().isEmpty()) {
            acces.sources().interventions().deParticipants(contexte, trouvee.membres(), periode.intervalle())
                    .forEach(occurrence -> occurrences.putIfAbsent(occurrence.identifiant(), occurrence));
        }
        return agenda(contexte, "Agenda de l'équipe " + trouvee.libelle(), periode,
                new ArrayList<>(occurrences.values()));
    }

    /** Les équipes actives que la vue d'équipe couvre, avec leurs membres : de quoi choisir un agenda ou un intervenant. */
    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public List<VueEquipe> equipes(ContexteAutorisation contexte) {
        AccesALaPlanification.exigerLaVueDEquipe(contexte);
        boolean limitee = contexte.estLimiteeALEquipe(AccesALaPlanification.EQUIPE);
        return acces.sources().organisation().equipes(contexte, null).stream().filter(Equipe::estActive)
                .filter(equipe -> !limitee || equipe.compte(contexte.identifiantUtilisateur()))
                .map(equipe -> new VueEquipe(equipe.identifiant().valeur().toString(), equipe.libelle(),
                        equipe.membres().stream().sorted().toList()))
                .toList();
    }

    private record Periode(LocalDate du, LocalDate au, Intervalle intervalle, Etendue etendue) {
    }

    private Periode periode(ContexteAutorisation contexte, Etendue etendue, LocalDate jour) {
        Etendue retenue = etendue == null ? Etendue.SEMAINE : etendue;
        LocalDate reference = jour == null ? acces.aujourdHui(contexte) : jour;
        LocalDate du = retenue == Etendue.JOUR ? reference
                : reference.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        LocalDate au = retenue == Etendue.JOUR ? du : du.plusDays(6);
        ZoneId fuseau = acces.fuseau(contexte);
        return new Periode(du, au, new Intervalle(du.atStartOfDay(fuseau).toInstant(),
                au.plusDays(1).atStartOfDay(fuseau).toInstant()), retenue);
    }

    private VueAgenda agenda(ContexteAutorisation contexte, String portee, Periode periode,
                             List<OccurrenceDIntervention> occurrences) {
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, occurrences);
        List<VueOccurrence> vues = lecture.vues(occurrences);
        List<VueJour> jours = new ArrayList<>();
        for (LocalDate jour = periode.du(); !jour.isAfter(periode.au()); jour = jour.plusDays(1)) {
            String date = jour.toString();
            jours.add(new VueJour(date, lecture.jourEnClair(jour),
                    vues.stream().filter(vue -> vue.jour().equals(date)).toList()));
        }
        return new VueAgenda(portee, periode.etendue().name(), periode.du().toString(), periode.au().toString(),
                lecture.fuseau().getId(), jours);
    }
}
