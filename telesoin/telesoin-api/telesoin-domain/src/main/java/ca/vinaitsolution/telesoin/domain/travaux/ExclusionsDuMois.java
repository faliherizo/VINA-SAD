package ca.vinaitsolution.telesoin.domain.travaux;

import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Devis 17.1 (ADR-0187) — ce que le rapport de disponibilité d'un mois retire du temps prévu : les fenêtres exclues du
 * calcul, non annulées, de l'environnement, pour la part qui tombe dans le mois. Les seules fenêtres qui y figurent ont
 * été admises annoncées à temps et sous le plafond : la politique a refusé les autres.
 *
 * @param plafondEnMinutes le plafond mensuel du Devis 17.1
 */
public record ExclusionsDuMois(EnvironnementDesTravaux environnement, YearMonth mois, long minutesExclues,
                               long plafondEnMinutes, List<FenetreExclue> fenetres) {

    public ExclusionsDuMois {
        fenetres = List.copyOf(fenetres);
    }

    /** Une fenêtre exclue, et les minutes qu'elle retire au mois. */
    public record FenetreExclue(UUID identifiant, Instant debut, Instant fin, long minutesDansLeMois) {
    }

    static ExclusionsDuMois calculer(EnvironnementDesTravaux environnement, YearMonth mois, ZoneId fuseau,
                                     List<FenetreDeTravaux> fenetres) {
        List<FenetreExclue> exclues = fenetres.stream()
                .filter(FenetreDeTravaux::estExclueDuCalcul)
                .filter(fenetre -> fenetre.annonce().environnement() == environnement)
                .map(fenetre -> new FenetreExclue(fenetre.identifiant(), fenetre.annonce().plage().debut(),
                        fenetre.annonce().plage().fin(), fenetre.annonce().plage().minutesDans(mois, fuseau)))
                .filter(exclue -> exclue.minutesDansLeMois() > 0)
                .toList();
        long minutes = exclues.stream().mapToLong(FenetreExclue::minutesDansLeMois).sum();
        return new ExclusionsDuMois(environnement, mois, minutes, PolitiqueDesTravaux.PLAFOND_MENSUEL.toMinutes(),
                exclues);
    }
}
