package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce que les consentements par finalité disent d'un traitement, pour un usager : admis, ou refusé
 * avec la phrase qui l'explique.
 */
public record VerdictDeConsentement(boolean estAdmis, String motif) {

    private static final VerdictDeConsentement ADMIS = new VerdictDeConsentement(true, null);

    public VerdictDeConsentement {
        if (!estAdmis && (motif == null || motif.isBlank())) {
            throw new RegleMetierViolee("refus.domaine.consentement.refus-faute-consentement-porte-toujours-son",
                    "Un refus faute de consentement porte toujours son motif.");
        }
    }

    public static VerdictDeConsentement admis() {
        return ADMIS;
    }

    public static VerdictDeConsentement refuse(String motif) {
        return new VerdictDeConsentement(false, motif);
    }

    /** Lève {@link ConsentementManquant} si le traitement est refusé. */
    public void exiger() {
        if (!estAdmis) {
            throw new ConsentementManquant(motif);
        }
    }
}
