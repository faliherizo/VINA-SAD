package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce que l'exploitation annonce (ADR-0187) : l'environnement, la plage, la portée, le motif — en français, et en
 * anglais s'il est rédigé (critère 1.2) —, et deux choix : des travaux urgents se passent du préavis du Devis 14.8;
 * une fenêtre exclue du calcul de disponibilité se soumet aux conditions du Devis 17.1.
 */
public record AnnonceDeTravaux(EnvironnementDesTravaux environnement, PlageDeTravaux plage, PorteeDesTravaux portee,
                               Motif motif, Regime regime) {

    public static final int MOTIF_AU_PLUS = 500;

    public AnnonceDeTravaux {
        if (environnement == null || plage == null || portee == null || motif == null || regime == null) {
            throw new RegleMetierViolee("refus.domaine.travaux.annonce-incomplete",
                    "Une annonce de travaux porte son environnement, sa plage, sa portée, son motif et son régime.");
        }
    }

    /**
     * Le motif, tel que les établissements le liront.
     *
     * @param enAnglais {@code null} s'il n'est pas rédigé
     */
    public record Motif(String enFrancais, String enAnglais) {

        public Motif {
            if (enFrancais == null || enFrancais.isBlank() || enFrancais.strip().length() > MOTIF_AU_PLUS) {
                throw new RegleMetierViolee("refus.domaine.travaux.motif",
                        "Des travaux annoncés portent leur motif : ce qui sera indisponible, et pourquoi "
                                + "({{maximum}} caractères au plus).",
                        ParametreDeRefus.nombre("maximum", MOTIF_AU_PLUS));
            }
            enFrancais = enFrancais.strip();
            enAnglais = enAnglais == null || enAnglais.isBlank() ? null : enAnglais.strip();
            if (enAnglais != null && enAnglais.length() > MOTIF_AU_PLUS) {
                throw new RegleMetierViolee("refus.domaine.travaux.motif-en-anglais",
                        "Le motif anglais compte au plus {{maximum}} caractères.",
                        ParametreDeRefus.nombre("maximum", MOTIF_AU_PLUS));
            }
        }
    }

    /**
     * @param urgente        correctif urgent : le préavis du Devis 14.8 ne s'applique pas (QR-32)
     * @param exclueDuCalcul la fenêtre est exclue du calcul de disponibilité (Devis 17.1)
     */
    public record Regime(boolean urgente, boolean exclueDuCalcul) {
    }
}
