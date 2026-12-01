package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;

/**
 * Instruction de destruction de l'organisme, consignée par l'exploitation (FONC-S06, FONC-S07;
 * Contrat 10.23.06 a) et b)).
 *
 * <p>L'instruction ne change jamais après sa consignation : son exécution est un fait distinct, le
 * {@link JournalDEffacement}, qui la référence. Ce qu'on peut dire d'elle — à exécuter, en retard,
 * exécutée dans le délai ou non — se calcule de ces deux faits, jamais ne se saisit.
 */
public record InstructionDeDestruction(Consignation consignation, TermesDeLInstruction termes) {

    public InstructionDeDestruction {
        if (consignation == null || termes == null) {
            throw new RegleMetierViolee("refus.domaine.donnees.instruction-destruction-porte-consignation-termes",
                    "Une instruction de destruction porte sa consignation et ses termes.");
        }
    }

    /** Consigne une instruction reçue; une instruction ne peut pas avoir été donnée dans le futur. */
    public static InstructionDeDestruction consigner(Consignation consignation, TermesDeLInstruction termes,
                                                     Clock horloge) {
        if (termes.recueLe().isAfter(LocalDate.now(horloge))) {
            throw new RegleMetierViolee("refus.domaine.donnees.date-instruction-peut-etre-future",
                    "La date de l'instruction ne peut pas être future.");
        }
        return new InstructionDeDestruction(consignation, termes);
    }

    /**
     * Refuse une exécution que l'état de l'établissement ne permet pas.
     *
     * <p>Détruire tout l'établissement n'a de sens qu'au terme du contrat, une fois l'établissement
     * clôturé : avant, ses usagers sont encore suivis, et l'extraction de leurs données (Contrat 10.06)
     * n'est peut-être pas faite. Une destruction ciblée, elle, se fait en cours de contrat.
     */
    public void exigerExecutable(EtatDuTenant etat) {
        if (termes.cible().toutLEtablissement() && etat != EtatDuTenant.CLOTURE) {
            throw new RegleMetierViolee("refus.domaine.donnees.destruction-fin-contrat-execute-etablissement-cloture",
                    "La destruction de fin de contrat ne s'exécute que sur un établissement clôturé.");
        }
    }

    /**
     * @param horloge au fuseau de l'établissement; une exécution, elle, se date au fuseau que son
     *                journal a inscrit
     */
    public SituationDeLInstruction situation(Optional<JournalDEffacement> execution, Clock horloge) {
        if (execution.isPresent()) {
            return execution.get().executeeLe().isAfter(termes.echeance())
                    ? SituationDeLInstruction.EXECUTEE_HORS_DELAI : SituationDeLInstruction.EXECUTEE_DANS_LE_DELAI;
        }
        return LocalDate.now(horloge).isAfter(termes.echeance())
                ? SituationDeLInstruction.ECHEANCE_DEPASSEE : SituationDeLInstruction.A_EXECUTER;
    }

    /** Jours jusqu'à l'échéance : zéro le jour même, négatif une fois le délai dépassé. */
    public long joursRestants(Clock horloge) {
        return ChronoUnit.DAYS.between(LocalDate.now(horloge), termes.echeance());
    }

    /** Fin du contrat dont la destruction de l'établissement découle, ou rien pour une destruction ciblée. */
    public Optional<LocalDate> finDuContrat() {
        return termes.cible().toutLEtablissement()
                ? Optional.of(termes.echeance().minusDays(TermesDeLInstruction.JOURS_APRES_LA_FIN_DU_CONTRAT))
                : Optional.empty();
    }
}
