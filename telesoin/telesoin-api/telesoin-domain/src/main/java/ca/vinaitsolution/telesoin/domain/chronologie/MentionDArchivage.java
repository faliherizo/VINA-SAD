package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Ce que le manifeste d'un paquet d'archive dit de sa conservation (critère 3.8, ADR-0138) : la durée et le lieu
 * que les réglages de l'établissement fixaient le jour de l'archivage. L'export ne les décide pas : il les inscrit.
 *
 * @param dureeMois        durée en mois, absente pour une archive permanente
 * @param conserverJusquAu dernier jour de conservation, absent pour une archive permanente
 * @param lieu             code du lieu d'archivage
 * @param destination      le conteneur dédié, ou à qui le paquet est remis
 * @param enClair          la phrase que le document lisible et le Bundle FHIR portent
 */
public record MentionDArchivage(Optional<Integer> dureeMois, Optional<LocalDate> conserverJusquAu, String lieu,
                                String lieuEnClair, Optional<String> destination, String enClair) {

    public MentionDArchivage {
        if (dureeMois == null || conserverJusquAu == null || destination == null || vide(lieu) || vide(lieuEnClair)
                || vide(enClair)) {
            throw new RegleMetierViolee("refus.domaine.chronologie.mention-d-archivage",
                    "La mention d'archivage dit la durée, le lieu et la phrase qui les énonce.");
        }
        if (dureeMois.isPresent() != conserverJusquAu.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.chronologie.mention-d-archivage-echeance",
                    "Une archive conservée en mois dit jusqu'à quel jour; une archive permanente n'a pas d'échéance.");
        }
    }

    /** Vrai si l'archive se conserve en permanence. */
    public boolean permanente() {
        return dureeMois.isEmpty();
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }
}
