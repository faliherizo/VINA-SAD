package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

/**
 * Les jours ouvrables du Québec qui comptent le préavis des travaux (Devis 14.8, ADR-0187) : du lundi au vendredi,
 * hors des jours fériés du contrat, que l'exploitation administre (ADR-0192) et que le soutien partage (ADR-0105).
 */
public record CalendrierOuvrable(ZoneId fuseau, JoursFeries joursFeries) {

    public CalendrierOuvrable {
        if (fuseau == null) {
            throw new RegleMetierViolee("refus.domaine.travaux.calendrier-sans-fuseau",
                    "Le calendrier des travaux a un fuseau.");
        }
        joursFeries = joursFeries == null ? JoursFeries.aucun() : joursFeries;
    }

    /** Un calendrier aux jours fériés figés. */
    public CalendrierOuvrable(ZoneId fuseau, Set<LocalDate> joursFeries) {
        this(fuseau, JoursFeries.parmi(joursFeries));
    }

    public boolean estOuvrable(LocalDate jour) {
        DayOfWeek semaine = jour.getDayOfWeek();
        return semaine != DayOfWeek.SATURDAY && semaine != DayOfWeek.SUNDAY && !joursFeries.contient(jour);
    }

    /**
     * Le premier jour où des travaux annoncés le jour donné peuvent commencer : il faut que {@code jours} jours
     * ouvrables entiers séparent l'avis des travaux, le jour de l'avis et celui des travaux exclus. Un avis donné un
     * lundi avec un préavis de 2 jours admet donc des travaux le jeudi.
     */
    public LocalDate premierJourAdmis(LocalDate jourDeLAvis, int jours) {
        LocalDate curseur = jourDeLAvis;
        int comptes = 0;
        while (comptes < jours) {
            curseur = curseur.plusDays(1);
            if (estOuvrable(curseur)) {
                comptes++;
            }
        }
        return curseur.plusDays(1);
    }
}
