package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.format.TextStyle;
import java.util.Locale;

/**
 * Un quart de travail de l'horaire type : le jour de la semaine où il commence, et sa plage (critère 5.1
 * du Devis). Le quart de nuit du dimanche, qui finit lundi matin, est un quart du dimanche.
 */
public record Quart(DayOfWeek jour, PlageDuJour plage) {

    private static final int SECONDES_PAR_JOUR = 24 * 60 * 60;

    public Quart {
        if (jour == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.quart-nomme-jour-semaine-commence",
                    "Un quart nomme le jour de la semaine où il commence.");
        }
        if (plage == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.quart-heure-debut-heure-fin",
                    "Un quart a une heure de début et une heure de fin.");
        }
    }

    /** Le jour en toutes lettres, pour les messages : « lundi », « dimanche ». */
    public String libelleDuJour() {
        return jour.getDisplayName(TextStyle.FULL, Locale.CANADA_FRENCH);
    }

    /** Début du quart en secondes depuis lundi minuit, à l'horloge murale. */
    int debutDansLaSemaine() {
        return (jour.getValue() - 1) * SECONDES_PAR_JOUR + plage.debut().toSecondOfDay();
    }

    /** Fin du quart en secondes depuis lundi minuit; dépasse la semaine pour un quart de dimanche soir. */
    int finDansLaSemaine() {
        return debutDansLaSemaine() + plage.dureeEnSecondes();
    }
}
