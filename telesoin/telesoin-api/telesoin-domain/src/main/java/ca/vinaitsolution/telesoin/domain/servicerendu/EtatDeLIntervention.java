package ca.vinaitsolution.telesoin.domain.servicerendu;

import java.util.Arrays;

/**
 * L'état d'une intervention au suivi (critère 5.6 du Devis, ADR-0051) : planifiée, non assignée, réalisée,
 * partiellement réalisée, non réalisée, refusée, reportée, annulée, suspendue ou remplacée. Énumération
 * technique : chaque état est <em>dérivé</em> par {@link InterventionSuivie#etat()} — rien ne le saisit —, et
 * ceux qui viennent d'un constat reprennent l'une des sept natures du critère 7.2.
 */
public enum EtatDeLIntervention {

    PLANIFIEE(null),
    NON_ASSIGNEE(null),
    REALISEE(NatureDeRealisation.REALISE),
    PARTIELLEMENT_REALISEE(NatureDeRealisation.PARTIELLEMENT_REALISE),
    NON_REALISEE(NatureDeRealisation.NON_REALISE),
    REFUSEE(NatureDeRealisation.REFUSE),
    REPORTEE(NatureDeRealisation.REPORTE),
    ANNULEE(NatureDeRealisation.ANNULE),
    SUSPENDUE(null),
    REMPLACEE(NatureDeRealisation.REMPLACE);

    private final NatureDeRealisation nature;

    EtatDeLIntervention(NatureDeRealisation nature) {
        this.nature = nature;
    }

    /** L'état que dit un constat de cette nature : chaque nature a le sien. */
    public static EtatDeLIntervention constate(NatureDeRealisation nature) {
        return Arrays.stream(values()).filter(etat -> etat.nature != null && etat.nature == nature).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Nature de réalisation sans état : " + nature));
    }
}
