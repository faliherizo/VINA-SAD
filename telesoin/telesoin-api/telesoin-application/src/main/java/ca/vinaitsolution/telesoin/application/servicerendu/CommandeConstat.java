package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Ce qu'on affirme d'un service, à la confirmation comme à la correction (critères 7.1 à 7.3 et 7.6). Les
 * heures sont locales à l'établissement; le service et le lieu, s'ils manquent, sont ceux du planifié; la
 * durée, si elle manque, est le temps entre le début et la fin.
 *
 * @param mode       le mécanisme de confirmation employé
 * @param provenance la pièce d'après laquelle on saisit a posteriori
 * @param motif      le motif de non-réalisation, s'il y a lieu
 * @param preuve     la preuve du mécanisme employé, s'il en exige une (ADR-0103)
 * @param modeDeRealisation le mode de réalisation d'un service rendu (addenda 3, Q19; ADR-0233) : une valeur active
 *                   du référentiel « mode-de-realisation »; absent, il reste non précisé
 */
public record CommandeConstat(ModeDeConfirmation mode, String provenance, UUID statut, UUID service,
                              LocalDateTime debut, LocalDateTime fin, Integer dureeMinutes, String lieu,
                              List<UUID> taches, UUID motif, String precision, CommandePreuve preuve,
                              UUID modeDeRealisation) {

    /** Un constat dont le mode de réalisation n'est pas précisé. */
    @SuppressWarnings("java:S107") // Commande à plat, désérialisée telle quelle du corps de la requête.
    public CommandeConstat(ModeDeConfirmation mode, String provenance, UUID statut, UUID service, LocalDateTime debut,
                           LocalDateTime fin, Integer dureeMinutes, String lieu, List<UUID> taches, UUID motif,
                           String precision, CommandePreuve preuve) {
        this(mode, provenance, statut, service, debut, fin, dureeMinutes, lieu, taches, motif, precision, preuve,
                null);
    }

    /** Un constat par un mécanisme sans preuve. */
    public CommandeConstat(ModeDeConfirmation mode, String provenance, UUID statut, UUID service, LocalDateTime debut,
                           LocalDateTime fin, Integer dureeMinutes, String lieu, List<UUID> taches, UUID motif,
                           String precision) {
        this(mode, provenance, statut, service, debut, fin, dureeMinutes, lieu, taches, motif, precision, null);
    }
}
