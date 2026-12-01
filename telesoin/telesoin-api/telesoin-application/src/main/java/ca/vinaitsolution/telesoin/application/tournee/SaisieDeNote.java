package ca.vinaitsolution.telesoin.application.tournee;

import ca.vinaitsolution.telesoin.domain.tournee.NoteSigneeHorsLigne;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * La note d'intervention rédigée hors ligne (critères 6.8 et 4.1 du Devis, ADR-0050) : son type, son texte,
 * sa durée et l'instant de l'intervention — celui de la visite, non celui de la synchronisation, sans quoi
 * toute note de terrain paraîtrait tardive (ADR-0039).
 *
 * @param signature la signature apposée sur l'appareil (addenda 1, Q24; ADR-0171); absente d'une note non signée,
 *                  comme toutes celles d'un appareil antérieur
 */
public record SaisieDeNote(UUID type, String resume, int dureeMinutes, Instant realiseeA,
                           SignatureDeTerrain signature) {

    /** Une note non signée. */
    public SaisieDeNote(UUID type, String resume, int dureeMinutes, Instant realiseeA) {
        this(type, resume, dureeMinutes, realiseeA, null);
    }

    /** La note signée de cette occurrence, telle que le domaine la vérifie; vide si elle n'est pas signée. */
    public Optional<NoteSigneeHorsLigne> signee(UUID occurrence) {
        return Optional.ofNullable(signature).map(signee -> new NoteSigneeHorsLigne(occurrence, type, dureeMinutes,
                realiseeA, resume, signee.versLeDomaine()));
    }

    /** La saisie en clair, telle que la réconciliation la relira. */
    public String enClair() {
        String note = "Note d'intervention : type " + type + ", réalisée à " + realiseeA + ", durée " + dureeMinutes
                + " min — " + resume;
        return signature == null ? note : note + " (signée hors ligne par " + signature.signataire() + " à "
                + signature.signeeA() + ", empreinte " + signature.empreinte() + ")";
    }
}
