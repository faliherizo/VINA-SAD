package ca.vinaitsolution.telesoin.application.tournee;

import java.time.Instant;
import java.util.UUID;

/**
 * La note d'intervention rédigée hors ligne (critères 6.8 et 4.1 du Devis, ADR-0050) : son type, son texte,
 * sa durée et l'instant de l'intervention — celui de la visite, non celui de la synchronisation, sans quoi
 * toute note de terrain paraîtrait tardive (ADR-0039).
 */
public record SaisieDeNote(UUID type, String resume, int dureeMinutes, Instant realiseeA) {

    /** La saisie en clair, telle que la réconciliation la relira. */
    public String enClair() {
        return "Note d'intervention : type " + type + ", réalisée à " + realiseeA + ", durée " + dureeMinutes
                + " min — " + resume;
    }
}
