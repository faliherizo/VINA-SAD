package ca.vinaitsolution.telesoin.application.tournee;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Le service rendu tel que l'intervenant l'a confirmé hors ligne (critères 6.8 et 7.6 du Devis, ADR-0050) :
 * le statut, et selon lui la période ou le motif. Heures locales à l'établissement; le service, le lieu et
 * les tâches sont ceux du planifié — la saisie de terrain ne les change pas.
 */
public record SaisieDeConfirmation(UUID statut, LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes,
                                   UUID motif, String precision) {

    /** La saisie en clair, telle que la réconciliation la relira. */
    public String enClair() {
        return "Confirmation : statut " + statut + ", début " + debut + ", fin " + fin + ", durée " + dureeMinutes
                + " min, motif " + motif + ", précision « " + (precision == null ? "" : precision) + " »";
    }
}
