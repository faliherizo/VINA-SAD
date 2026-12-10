package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce que les consentements par finalité disent d'un traitement, pour un usager : admis, ou refusé
 * avec la phrase qui l'explique.
 *
 * @param estAdmis vrai si le traitement peut avoir lieu
 * @param refus    la phrase qui explique le refus, traduisible (critère 1.2, ADR-0123); nulle pour un accord
 */
public record VerdictDeConsentement(boolean estAdmis, MotifDeRefus refus) {

    private static final VerdictDeConsentement ADMIS = new VerdictDeConsentement(true, null);

    public VerdictDeConsentement {
        if (!estAdmis && refus == null) {
            throw new RegleMetierViolee("refus.domaine.consentement.refus-faute-consentement-porte-toujours-son",
                    "Un refus faute de consentement porte toujours son motif.");
        }
    }

    public static VerdictDeConsentement admis() {
        return ADMIS;
    }

    public static VerdictDeConsentement refuse(MotifDeRefus refus) {
        return new VerdictDeConsentement(false, refus);
    }

    /** La phrase du refus, en français; nulle pour un accord. */
    public String motif() {
        return refus == null ? null : refus.enFrancais();
    }

    /** Lève {@link ConsentementManquant} si le traitement est refusé. */
    public void exiger() {
        if (!estAdmis) {
            throw new ConsentementManquant(refus);
        }
    }
}
