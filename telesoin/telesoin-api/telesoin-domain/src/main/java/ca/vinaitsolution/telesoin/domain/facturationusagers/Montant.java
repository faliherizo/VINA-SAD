package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Un montant en dollars canadiens, exact au cent (US-630, ADR-0250).
 *
 * <p>Décimal exact, jamais un {@code double} : un relevé clos est figé par une empreinte calculée sur son texte, et un
 * flottant écrit {@code 0.30000000000000004} là où l'on attend {@code 0.30}. Un montant n'est jamais négatif : une
 * correction s'écrit par un avoir, montant positif qui se déduit, jamais par un relevé négatif.
 *
 * <p>Seul {@link #mensualite} arrondit, une fois, au cent le plus proche (demi vers le haut, l'usage commercial) : le
 * nombre d'usagers multiplie le coût unitaire annuel avant la division par douze, pour qu'aucun arrondi par usager ne
 * s'accumule.
 */
public record Montant(BigDecimal valeur) implements Comparable<Montant> {

    /** Deux décimales : le cent. */
    public static final int ECHELLE = 2;

    private static final BigDecimal PLAFOND = new BigDecimal("1000000000000");
    private static final BigDecimal MOIS_PAR_ANNEE = BigDecimal.valueOf(12);

    public static final Montant ZERO = new Montant(BigDecimal.ZERO);

    public Montant {
        if (valeur == null || valeur.signum() < 0 || valeur.compareTo(PLAFOND) >= 0) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.montant-positif-borne",
                    "Un montant est positif ou nul et inférieur à mille milliards de dollars.");
        }
        if (valeur.stripTrailingZeros().scale() > ECHELLE) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.montant-au-cent",
                    "Un montant s'exprime au cent près : deux décimales au plus.");
        }
        valeur = valeur.setScale(ECHELLE, RoundingMode.UNNECESSARY);
    }

    /** Le montant écrit en décimal ({@code 1234.5}, {@code 1234.50}); toute autre écriture est refusée. */
    public static Montant de(String decimal) {
        try {
            return new Montant(new BigDecimal(decimal == null ? "" : decimal.strip()));
        } catch (NumberFormatException illisible) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.montant-illisible",
                    "Un montant s'écrit en chiffres, avec un point décimal.");
        }
    }

    /** La part mensuelle de {@code nombre} unités à ce coût unitaire annuel : nombre × annuel ÷ 12, arrondie au cent. */
    public Montant mensualite(long nombre) {
        if (nombre < 0) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.nombre-d-unites-positif",
                    "Un nombre d'unités facturées est positif ou nul.");
        }
        return new Montant(valeur.multiply(BigDecimal.valueOf(nombre))
                .divide(MOIS_PAR_ANNEE, ECHELLE, RoundingMode.HALF_UP));
    }

    public Montant plus(Montant autre) {
        return new Montant(valeur.add(autre.valeur));
    }

    /** La différence, jamais négative : la déduction d'un avoir ne dépasse jamais ce qu'elle corrige. */
    public Montant moins(Montant autre) {
        if (autre.compareTo(this) > 0) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.deduction-excede-montant",
                    "Une déduction ne dépasse jamais le montant qu'elle corrige.");
        }
        return new Montant(valeur.subtract(autre.valeur));
    }

    public boolean estNul() {
        return valeur.signum() == 0;
    }

    @Override
    public int compareTo(Montant autre) {
        return valeur.compareTo(autre.valeur);
    }

    /** L'écriture canonique, deux décimales et un point : celle des exports et de l'empreinte. */
    @Override
    public String toString() {
        return valeur.toPlainString();
    }
}
