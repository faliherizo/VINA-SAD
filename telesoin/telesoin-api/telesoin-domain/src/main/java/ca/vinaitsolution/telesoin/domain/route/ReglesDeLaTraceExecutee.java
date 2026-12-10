package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import java.time.LocalDate;

/**
 * Ce que l'établissement règle du tracé de la route exécutée (critère 6.6 du Devis, ADR-0207). Recueillir la position
 * d'un intervenant pendant sa tournée est un choix de vie privée qui revient à l'organisme : le recueil est
 * <strong>éteint par défaut</strong>, et rien n'est relevé tant qu'il ne l'a pas allumé.
 *
 * <p>Allumé, il garde la minimisation de la confirmation géolocalisée (ADR-0103) : une position plus incertaine que la
 * tolérance par défaut ({@value ReglesDePosition#TOLERANCE_PAR_DEFAUT} m) ne dit rien d'utile et n'est pas gardée, et
 * chaque position est ramenée sur une grille dont le pas ne descend pas sous
 * {@value ReglesDePosition#ARRONDI_MINIMAL} m. La conservation est bornée : au-delà, la trace s'oublie.
 *
 * @param recueillie        vrai si l'établissement recueille le tracé
 * @param conservationJours jours pendant lesquels une trace se garde, le jour de la tournée compris
 * @param pasMetres         pas de la grille sur laquelle chaque position est ramenée
 */
public record ReglesDeLaTraceExecutee(boolean recueillie, int conservationJours, int pasMetres) {

    public static final int CONSERVATION_MINIMALE_JOURS = 1;
    public static final int CONSERVATION_MAXIMALE_JOURS = 90;
    public static final int CONSERVATION_PAR_DEFAUT_JOURS = 30;

    public ReglesDeLaTraceExecutee {
        if (conservationJours < CONSERVATION_MINIMALE_JOURS || conservationJours > CONSERVATION_MAXIMALE_JOURS) {
            throw new RegleMetierViolee("refus.domaine.route.trace-executee-conservee-entre-jours",
                    "Le tracé de la route exécutée se conserve de {{minimum}} à {{maximum}} jours.",
                    ParametreDeRefus.texte("minimum", String.valueOf(CONSERVATION_MINIMALE_JOURS)),
                    ParametreDeRefus.texte("maximum", String.valueOf(CONSERVATION_MAXIMALE_JOURS)));
        }
        if (pasMetres < ReglesDePosition.ARRONDI_MINIMAL || pasMetres > ReglesDePosition.ARRONDI_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.route.pas-trace-executee-compris-entre-m",
                    "Le pas du tracé de la route exécutée est compris entre {{minimum}} et {{maximum}} m.",
                    ParametreDeRefus.texte("minimum", String.valueOf(ReglesDePosition.ARRONDI_MINIMAL)),
                    ParametreDeRefus.texte("maximum", String.valueOf(ReglesDePosition.ARRONDI_MAXIMAL)));
        }
    }

    /** Les règles d'un établissement qui n'a rien décidé : aucun recueil. */
    public static ReglesDeLaTraceExecutee eteinte() {
        return new ReglesDeLaTraceExecutee(false, CONSERVATION_PAR_DEFAUT_JOURS, ReglesDePosition.ARRONDI_PAR_DEFAUT);
    }

    /** Incertitude au-delà de laquelle une position n'est pas gardée : la tolérance de la géolocalisation. */
    public int incertitudeMaximaleMetres() {
        return ReglesDePosition.TOLERANCE_PAR_DEFAUT;
    }

    /** Premier jour dont la trace se garde encore : aujourd'hui, et les jours précédents de la conservation. */
    public LocalDate premierJourConserve(LocalDate aujourdHui) {
        return aujourdHui.minusDays(conservationJours - 1L);
    }

    /**
     * Vrai si la trace de ce jour se garde encore aujourd'hui. Un jour à venir n'a pas encore de trace : aucun relevé
     * daté dans l'avenir n'est reçu.
     */
    public boolean conserve(LocalDate jour, LocalDate aujourdHui) {
        return !jour.isBefore(premierJourConserve(aujourdHui));
    }
}
