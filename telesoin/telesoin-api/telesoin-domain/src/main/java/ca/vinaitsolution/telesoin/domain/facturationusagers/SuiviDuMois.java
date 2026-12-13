package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Un épisode de suivi tel que la facturation le lit pour un mois (US-630, ADR-0250) : son usager, ses premier et
 * dernier jours et ses suspensions, dans le calendrier de l'établissement. Rien d'autre du dossier.
 *
 * @param fin jour de la clôture, ou {@code null} pour un suivi encore ouvert
 */
public record SuiviDuMois(UUID episode, IdentifiantUsager usager, LocalDate debut, LocalDate fin,
                          List<PeriodeSuspendue> suspensions) {

    public SuiviDuMois {
        if (episode == null || usager == null || debut == null || fin != null && fin.isBefore(debut)) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.suivi-du-mois-ordonne",
                    "Un suivi lu pour la facturation porte son épisode, son usager et son premier jour, et sa "
                            + "clôture ne le précède pas.");
        }
        suspensions = List.copyOf(suspensions == null ? List.of() : suspensions);
    }

    /** Vrai si le suivi est ouvert ce jour-là, actif ou suspendu. */
    public boolean estOuvertLe(LocalDate jour) {
        return !jour.isBefore(debut) && (fin == null || !jour.isAfter(fin));
    }

    /** Vrai si le suivi a, pendant ce mois, au moins un jour de suivi actif : c'est ce qui rend l'usager facturable. */
    public boolean aUnJourActifDans(MoisDeFacturation mois) {
        for (LocalDate jour = mois.premierJour(); !jour.isAfter(mois.dernierJour()); jour = jour.plusDays(1)) {
            if (estActifLe(jour)) {
                return true;
            }
        }
        return false;
    }

    public boolean commenceDans(MoisDeFacturation mois) {
        return mois.contient(debut);
    }

    public boolean finitDans(MoisDeFacturation mois) {
        return fin != null && mois.contient(fin);
    }

    private boolean estActifLe(LocalDate jour) {
        return estOuvertLe(jour) && suspensions.stream().noneMatch(suspension -> suspension.suspendTout(jour));
    }
}
