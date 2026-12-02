package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaContinuite.VuePropositionDeContinuite;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.domain.continuite.JoursDAbsence;
import ca.vinaitsolution.telesoin.domain.continuite.PropositionDeContinuite;
import ca.vinaitsolution.telesoin.domain.continuite.SeuilDeTransfertTemporaire;
import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * Proposer, pour chaque absence d'un intervenant, la voie de continuité que fixe le seuil de son type (US-584,
 * critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0186) : le transfert temporaire de sa charge au-delà du seuil, la
 * réaffectation occurrence par occurrence en deçà, le jour en cours toujours à l'occurrence.
 *
 * <p>La proposition ne fait rien : le pilotage la confirme par le transfert ou par les remplacements, chacun journalisé
 * et tracé. Sa lecture est elle-même au journal, comme celle des occurrences à remplacer.
 */
public class ProposerLaContinuite {

    /** Un trimestre d'absences à venir : l'horizon de lecture de la continuité. */
    static final int JOURS_D_HORIZON = ControleurDesAssignations.JOURS_PAR_LECTURE;

    private final AccesALaPlanification acces;
    private final DepotAbsences absences;

    public ProposerLaContinuite(SourcesDeLaPlanification sources, DepotAbsences absences) {
        this.acces = new AccesALaPlanification(sources);
        this.absences = absences;
    }

    /** Les absences actives de l'intervenant, en cours ou à venir d'ici un trimestre, chacune avec sa proposition. */
    @Journalise(ActeJournalise.PROPOSER_LA_CONTINUITE)
    public List<VuePropositionDeContinuite> propositions(ContexteAutorisation contexte, String intervenant) {
        AccesALaPlanification.exigerLaContinuite(contexte);
        String vise = acces.intervenantCouvert(contexte, intervenant, AccesALaPlanification.CONTINUITE);
        ZoneId fuseau = acces.fuseau(contexte);
        LocalDate aujourdHui = acces.aujourdHui(contexte);
        Intervalle horizon = new Intervalle(aujourdHui.atStartOfDay(fuseau).toInstant(),
                aujourdHui.plusDays(JOURS_D_HORIZON).atStartOfDay(fuseau).toInstant());
        Function<IdentifiantValeur, ValeurDeReferentiel> types = acces.sources().referentiels()
                .resolveur(contexte.etablissement(), ReferentielsDesHoraires.TYPE_D_ABSENCE);
        return absences.sur(contexte, List.of(vise), horizon).stream().filter(Absence::estActive)
                .sorted(Comparator.comparing(absence -> absence.periode().debut()))
                .map(absence -> vue(absence, jours(absence, fuseau), types.apply(absence.type()), aujourdHui))
                .toList();
    }

    /**
     * Les jours civils de l'absence; sa fin est exclue, une absence jusqu'à minuit ne touche pas le lendemain. Le dépôt
     * ne rend que les absences qui finissent après le début d'aujourd'hui : leur dernier jour n'est jamais passé.
     */
    private static JoursDAbsence jours(Absence absence, ZoneId fuseau) {
        return new JoursDAbsence(LocalDate.ofInstant(absence.periode().debut(), fuseau),
                LocalDate.ofInstant(absence.periode().fin().minusNanos(1), fuseau));
    }

    private static VuePropositionDeContinuite vue(Absence absence, JoursDAbsence jours, ValeurDeReferentiel type,
                                                  LocalDate aujourdHui) {
        SeuilDeTransfertTemporaire seuil = SeuilDeTransfertTemporaire.selon(
                type.attribut(ReferentielsDesHoraires.ATTRIBUT_SEUIL_DE_TRANSFERT));
        PropositionDeContinuite proposition = PropositionDeContinuite.pour(jours, seuil, aujourdHui);
        return new VuePropositionDeContinuite(absence.identifiant().toString(), absence.intervenant(),
                new VueChoix(type.id().valeur().toString(), type.code(), type.libelles().francais()),
                jours.du().toString(), jours.au().toString(), jours.nombre(), seuil.jours(),
                proposition.voie().name(), debut(proposition.aLOccurrence()), fin(proposition.aLOccurrence()),
                debut(proposition.enTransfert()), fin(proposition.enTransfert()));
    }

    private static String debut(Optional<JoursDAbsence> jours) {
        return jours.map(partie -> partie.du().toString()).orElse(null);
    }

    private static String fin(Optional<JoursDAbsence> jours) {
        return jours.map(partie -> partie.au().toString()).orElse(null);
    }
}
