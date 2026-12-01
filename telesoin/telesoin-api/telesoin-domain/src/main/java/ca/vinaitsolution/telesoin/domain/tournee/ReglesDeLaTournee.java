package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;

/**
 * Ce que l'établissement règle de la tournée hors ligne (critères 6.8 et 16.11 du Devis, ADR-0050).
 *
 * <p>La conservation est une valeur de produit tant que la question 6.8 (durée maximale hors ligne) reste
 * ouverte : vingt-quatre heures par défaut, soixante-douze au plus — au-delà, un téléphone perdu en fin de
 * semaine garderait les visites de la semaine suivante. L'appareil efface le paquet à l'échéance, même sans
 * réseau.
 *
 * @param joursSuivants jours après aujourd'hui que le paquet emporte (0 : le jour seul; 1 : et le lendemain)
 * @param conservation  durée de vie du paquet sur l'appareil, comptée du téléchargement
 */
public record ReglesDeLaTournee(int joursSuivants, Duration conservation) {

    public static final int JOURS_SUIVANTS_MAXIMUM = 2;
    public static final int CONSERVATION_MAXIMALE_HEURES = 72;
    public static final int CONSERVATION_PAR_DEFAUT_HEURES = 24;

    public ReglesDeLaTournee {
        if (joursSuivants < 0 || joursSuivants > JOURS_SUIVANTS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.tournee.paquet-tournee-emporte-0-jours-suivants",
                    "Le paquet de tournée emporte de 0 à {{joursSuivantsMaximum}} jours suivants.",
                    ParametreDeRefus.texte("joursSuivantsMaximum", String.valueOf(JOURS_SUIVANTS_MAXIMUM)));
        }
        if (conservation == null || conservation.compareTo(Duration.ofHours(1)) < 0
                || conservation.compareTo(Duration.ofHours(CONSERVATION_MAXIMALE_HEURES)) > 0) {
            throw new RegleMetierViolee("refus.domaine.tournee.paquet-tournee-conserve-1-heures-appareil",
                    "Le paquet de tournée se conserve de 1 à {{conservationMaximaleHeures}} heures sur l'appareil.",
                    ParametreDeRefus.texte("conservationMaximaleHeures", String.valueOf(CONSERVATION_MAXIMALE_HEURES)));
        }
    }

    /** Règles d'un établissement qui n'a rien réglé : le jour seul, vingt-quatre heures. */
    public static ReglesDeLaTournee parDefaut() {
        return new ReglesDeLaTournee(0, Duration.ofHours(CONSERVATION_PAR_DEFAUT_HEURES));
    }

    /** Dernier jour que le paquet emporte. */
    public LocalDate dernierJour(LocalDate aujourdHui) {
        return aujourdHui.plusDays(joursSuivants);
    }

    /** Instant où l'appareil doit avoir effacé le paquet téléchargé à cet instant. */
    public Instant expiration(Instant telechargeA) {
        return telechargeA.plus(conservation);
    }
}
