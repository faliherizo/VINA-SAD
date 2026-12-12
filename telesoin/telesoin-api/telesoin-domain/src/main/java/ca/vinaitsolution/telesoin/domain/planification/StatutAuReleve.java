package ca.vinaitsolution.telesoin.domain.planification;

/**
 * Ce qu'il advient d'un rendez-vous au moment du relevé (critère 17.6; ADR-0230). Un rendez-vous annulé ou suspendu
 * reste au relevé, avec son statut : en cas d'indisponibilité de la solution, l'organisme doit savoir aussi qu'une
 * visite n'aura pas lieu.
 */
public enum StatutAuReleve {

    /** Planifié à l'heure prévue. */
    PREVU,
    /** Planifié, mais déplacé depuis la planification. */
    DEPLACE,
    /** Tenu en attente avec les services de l'usager : il n'aura pas lieu tant qu'ils ne reprennent pas. */
    SUSPENDU,
    /** Annulé : il n'aura pas lieu. */
    ANNULE;

    /** L'annulation l'emporte sur la suspension, qui l'emporte sur le déplacement. */
    public static StatutAuReleve de(boolean annule, boolean suspendu, boolean deplace) {
        if (annule) {
            return ANNULE;
        }
        if (suspendu) {
            return SUSPENDU;
        }
        return deplace ? DEPLACE : PREVU;
    }
}
