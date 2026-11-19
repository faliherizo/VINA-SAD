package ca.vinaitsolution.telesoin.domain.questionnaire;

/** Clés des référentiels que déclare le module des questionnaires (ADR-0004, ADR-0032). */
public final class ReferentielsDesFormulaires {

    /**
     * Contextes d'intervention — à domicile, par téléconsultation, au téléphone, en établissement :
     * la dernière dimension d'applicabilité du critère 4.9, que l'intervenante déclare en ouvrant
     * une saisie.
     */
    public static final String CONTEXTE_D_INTERVENTION = "contexte-d-intervention";

    private ReferentielsDesFormulaires() {
    }
}
