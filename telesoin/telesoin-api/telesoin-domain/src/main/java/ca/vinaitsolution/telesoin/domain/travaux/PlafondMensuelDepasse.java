package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.YearMonth;

/**
 * Devis 17.1 (ADR-0187) — la fenêtre porterait au-delà de 4 heures les fenêtres exclues du calcul de disponibilité,
 * pour un environnement et un mois.
 */
public class PlafondMensuelDepasse extends RegleMetierViolee {

    public PlafondMensuelDepasse(long minutes, YearMonth mois) {
        super("refus.domaine.travaux.plafond-mensuel-depasse",
                "Les fenêtres exclues du calcul de disponibilité totaliseraient {{minutes}} minutes en {{mois}} : "
                        + "le plafond est de {{plafond}} minutes par mois.",
                ParametreDeRefus.nombre("minutes", minutes), ParametreDeRefus.texte("mois", mois.toString()),
                ParametreDeRefus.nombre("plafond", PolitiqueDesTravaux.PLAFOND_MENSUEL.toMinutes()));
    }
}
