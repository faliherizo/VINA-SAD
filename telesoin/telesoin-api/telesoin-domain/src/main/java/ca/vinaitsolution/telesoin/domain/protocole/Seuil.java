package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;

/**
 * Bornes de normalité d'un paramètre pour un usager donné. Objet valeur immuable : c'est cette
 * valeur, et non une référence au seuil courant, qui est recopiée dans une alerte au moment de sa
 * génération (décision d'architecture AD-03, réponse à la question 15 de l'avis).
 *
 * <p>Une borne absente signifie « pas de limite de ce côté ». Les deux ne peuvent pas être absentes
 * en même temps : un seuil sans borne ne veut rien dire.
 */
public record Seuil(BigDecimal borneInferieure, BigDecimal borneSuperieure) {

    public Seuil {
        if (borneInferieure == null && borneSuperieure == null) {
            throw new RegleMetierViolee("refus.domaine.protocole.seuil-doit-comporter-moins-borne",
                    "Un seuil doit comporter au moins une borne.");
        }
        if (borneInferieure != null && borneSuperieure != null
                && borneInferieure.compareTo(borneSuperieure) > 0) {
            throw new RegleMetierViolee("refus.domaine.protocole.borne-inferieure-seuil-peut-exceder-borne-superieure",
                    "La borne inférieure d'un seuil ne peut pas excéder sa borne supérieure.");
        }
    }

    public static Seuil entre(double inferieure, double superieure) {
        return new Seuil(BigDecimal.valueOf(inferieure), BigDecimal.valueOf(superieure));
    }

    public static Seuil auMoins(double inferieure) {
        return new Seuil(BigDecimal.valueOf(inferieure), null);
    }

    public static Seuil auPlus(double superieure) {
        return new Seuil(null, BigDecimal.valueOf(superieure));
    }

    public boolean estDepasse(BigDecimal valeur) {
        if (valeur == null) {
            return false;
        }
        boolean sousLaBorne = borneInferieure != null && valeur.compareTo(borneInferieure) < 0;
        boolean auDessusDeLaBorne = borneSuperieure != null && valeur.compareTo(borneSuperieure) > 0;
        return sousLaBorne || auDessusDeLaBorne;
    }

    public String description() {
        if (borneInferieure == null) {
            return "≤ " + lisible(borneSuperieure);
        }
        if (borneSuperieure == null) {
            return "≥ " + lisible(borneInferieure);
        }
        return lisible(borneInferieure) + " – " + lisible(borneSuperieure);
    }

    /** Présentation destinée à l'intervenant : « 92 » plutôt que « 92.0 ». */
    private static String lisible(BigDecimal borne) {
        return borne.stripTrailingZeros().toPlainString();
    }
}
