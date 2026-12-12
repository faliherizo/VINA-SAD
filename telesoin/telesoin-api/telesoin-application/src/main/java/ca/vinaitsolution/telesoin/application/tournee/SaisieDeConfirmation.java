package ca.vinaitsolution.telesoin.application.tournee;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Le service rendu tel que l'intervenant l'a confirmé hors ligne (critères 6.8, 7.1 et 7.6 du Devis, ADR-0050) :
 * le statut, et selon lui la période ou le motif. Heures locales à l'établissement.
 *
 * <p>Critère 7.1 (US-620) : comme à l'écran web, la saisie de terrain peut aussi dire le service rendu, le lieu et
 * les tâches réalisées. Un service ou un lieu absent est celui du planifié — le cas d'utilisation des services
 * rendus le résout et vérifie le reste, au rejeu comme en ligne.
 *
 * @param preuve  la preuve recueillie hors ligne (ADR-0118); absente, l'intervenant confirme seul
 * @param service le service rendu, s'il diffère du planifié
 * @param lieu    le lieu de la prestation, s'il diffère du planifié
 * @param taches  les tâches réalisées cochées; vide si aucune
 * @param modeDeRealisation le mode de réalisation dit sur l'appareil (addenda 3, Q19; ADR-0233); absent d'une saisie
 *                antérieure, il reste non précisé
 */
public record SaisieDeConfirmation(UUID statut, LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes,
                                   UUID motif, String precision, PreuveDeTerrain preuve, UUID service, String lieu,
                                   List<UUID> taches, UUID modeDeRealisation) {

    public SaisieDeConfirmation {
        lieu = lieu == null || lieu.isBlank() ? null : lieu.strip();
        taches = taches == null ? List.of() : List.copyOf(taches);
    }

    /** Une confirmation sans mode de réalisation : saisie avant l'addenda 3, il reste non précisé. */
    @SuppressWarnings("java:S107") // Saisie à plat, désérialisée telle quelle de la file de l'appareil.
    public SaisieDeConfirmation(UUID statut, LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes, UUID motif,
                                String precision, PreuveDeTerrain preuve, UUID service, String lieu,
                                List<UUID> taches) {
        this(statut, debut, fin, dureeMinutes, motif, precision, preuve, service, lieu, taches, null);
    }

    /** Une confirmation avec preuve, sans service, lieu ni tâches : ceux du planifié. */
    public SaisieDeConfirmation(UUID statut, LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes, UUID motif,
                                String precision, PreuveDeTerrain preuve) {
        this(statut, debut, fin, dureeMinutes, motif, precision, preuve, null, null, List.of());
    }

    /** Une confirmation sans preuve. */
    public SaisieDeConfirmation(UUID statut, LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes, UUID motif,
                                String precision) {
        this(statut, debut, fin, dureeMinutes, motif, precision, null);
    }

    /** La saisie en clair, telle que la réconciliation la relira. */
    public String enClair() {
        return "Confirmation : statut " + statut + ", début " + debut + ", fin " + fin + ", durée " + dureeMinutes
                + " min, motif " + motif + ", précision « " + (precision == null ? "" : precision) + " »"
                + (service == null ? "" : ", service " + service)
                + (lieu == null ? "" : ", lieu « " + lieu + " »")
                + (taches.isEmpty() ? "" : ", tâches " + taches)
                + (modeDeRealisation == null ? "" : ", mode de réalisation " + modeDeRealisation)
                + (preuve == null ? "" : ", " + preuve.enClair());
    }
}
