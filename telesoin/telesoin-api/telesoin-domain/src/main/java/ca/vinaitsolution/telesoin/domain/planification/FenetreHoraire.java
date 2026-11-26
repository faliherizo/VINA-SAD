package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.LocalTime;

/**
 * La fenêtre horaire d'une intervention, en heures locales de l'établissement (critère 5.2, ADR-0040) :
 * « entre 8 h et 11 h ». L'intervention y est prévue à son début, et doit y tenir entière.
 *
 * <p>Une fenêtre ne franchit pas minuit : une visite de nuit se planifie en deux fenêtres, ou le
 * lendemain. La règle simple évite qu'un jour de planification déborde sur le suivant sans qu'on le
 * voie à l'agenda.
 */
public record FenetreHoraire(LocalTime debut, LocalTime fin) {

    public FenetreHoraire {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-horaire-debut-fin",
                    "Une fenêtre horaire a un début et une fin.");
        }
        if (!fin.isAfter(debut)) {
            throw new RegleMetierViolee("refus.domaine.planification.fenetre-horaire-finit-apres-son-debut-meme-jour",
                    "La fenêtre horaire finit après son début, le même jour.");
        }
    }

    public Duration duree() {
        return Duration.between(debut, fin);
    }

    /** Vrai si une intervention de cette durée tient dans la fenêtre. */
    public boolean admet(Duration duree) {
        return duree.compareTo(duree()) <= 0;
    }
}
