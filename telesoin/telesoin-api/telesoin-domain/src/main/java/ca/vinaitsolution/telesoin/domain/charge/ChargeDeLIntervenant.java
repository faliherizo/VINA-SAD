package ca.vinaitsolution.telesoin.domain.charge;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La charge de cas d'un intervenant, rapportée à sa cible (critère 5.10 du Devis, ADR-0045).
 *
 * <p>La cible est le paramètre « charge de cas cible par intervenant » (ADR-0024) qui vaut à son port
 * d'attache — unité, puis territoire, puis établissement. Zéro signifie « aucune cible fixée » : on ne dit
 * alors ni dépassement ni place libre, plutôt que de prétendre à une capacité que l'établissement n'a pas
 * décidée.
 *
 * @param usagers nombre d'usagers distincts qui lui sont attribués
 */
public record ChargeDeLIntervenant(String intervenant, long usagers, long cible) {

    public ChargeDeLIntervenant {
        if (intervenant == null || intervenant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.charge.charge-cas-nomme-intervenant",
                    "Une charge de cas nomme son intervenant.");
        }
        if (usagers < 0 || cible < 0) {
            throw new RegleMetierViolee("refus.domaine.charge.charge-cas-compte-ni-usagers-ni-cible",
                    "Une charge de cas ne compte ni usagers ni cible négatifs.");
        }
    }

    public boolean aUneCible() {
        return cible > 0;
    }

    /** Usagers au-delà de la cible; zéro si elle n'est pas atteinte ou s'il n'y en a pas. */
    public long depassement() {
        return aUneCible() ? Math.max(0, usagers - cible) : 0;
    }

    /** Usagers qu'on peut encore lui attribuer avant d'atteindre la cible; zéro sans cible. */
    public long placesLibres() {
        return aUneCible() ? Math.max(0, cible - usagers) : 0;
    }

    /** Charge en pour cent de la cible, arrondie; -1 sans cible. */
    public long pourcentage() {
        return aUneCible() ? Math.round(usagers * 100.0 / cible) : -1;
    }
}
