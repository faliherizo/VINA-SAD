package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;

/**
 * Devis 14.8 et 17.1 (ADR-0187) — l'avis arrive trop tard : moins de 20 ou 30 jours ouvrables avant les travaux, ou
 * moins de 7 jours civils avant une fenêtre qu'on voudrait exclure du calcul de disponibilité. Le refus dit le premier
 * jour qui aurait respecté le préavis.
 */
public class AvisTropTardif extends RegleMetierViolee {

    /** Le préavis du Devis 14.8, en jours ouvrables selon l'environnement. */
    public AvisTropTardif(EnvironnementDesTravaux environnement, LocalDate admis) {
        super("refus.domaine.travaux.preavis-insuffisant",
                "Des travaux qui touchent l'environnement {{environnement}} s'annoncent au moins {{jours}} jours "
                        + "ouvrables à l'avance : premier début admis le {{admis}}.",
                ParametreDeRefus.texte("environnement", environnement.name()),
                ParametreDeRefus.nombre("jours", environnement.joursOuvrablesDePreavis()),
                ParametreDeRefus.jour("admis", admis));
    }

    /** Le préavis d'une fenêtre exclue du calcul de disponibilité, en jours civils (Devis 17.1). */
    public AvisTropTardif(LocalDate admis) {
        super("refus.domaine.travaux.preavis-d-exclusion-insuffisant",
                "Une fenêtre exclue du calcul de disponibilité s'annonce au moins {{jours}} jours civils à "
                        + "l'avance : premier début admis le {{admis}}.",
                ParametreDeRefus.nombre("jours", PolitiqueDesTravaux.PREAVIS_D_EXCLUSION.toDays()),
                ParametreDeRefus.jour("admis", admis));
    }
}
