package ca.vinaitsolution.telesoin.domain.objetconnecte;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

/**
 * Résultat du décodage d'une trame : un paramètre, sa valeur, et l'instant où l'appareil l'a prise.
 *
 * <p>L'horodatage est celui de l'<strong>appareil</strong> lorsqu'il en fournit un, non celui de la
 * réception. La distinction porte tout le sens de la section 17.2 de l'avis : une mesure prise à
 * 8 h et reçue à 14 h dit qu'il y a eu six heures sans connectivité, ce qu'un horodatage de
 * réception effacerait — et l'on conclurait à un défaut d'adhésion de l'usager là où il y a un
 * défaut de réseau.
 */
public record LectureDecodee(Parametre parametre, BigDecimal valeur, Instant priseA) {

    public LectureDecodee {
        if (parametre == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.lecture-decodee-porte-toujours-parametre",
                    "Une lecture décodée porte toujours son paramètre.");
        }
        if (valeur == null) {
            throw new RegleMetierViolee("refus.domaine.objetconnecte.lecture-decodee-porte-toujours-valeur",
                    "Une lecture décodée porte toujours sa valeur.");
        }
    }

    /** Lecture sans horodatage d'appareil : la réception fera foi, faute de mieux. */
    public static LectureDecodee sansHorodatage(Parametre parametre, BigDecimal valeur) {
        return new LectureDecodee(parametre, valeur, null);
    }

    public Optional<Instant> horodatageDeLAppareil() {
        return Optional.ofNullable(priseA);
    }
}
