package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Un avoir sur un mois clos (entra-id.md, B.4 point 4; US-630, ADR-0250) : la correction d'un relevé figé, en ajout
 * seul. Le relevé reste ce qu'il était; le net du mois est son montant moins ses avoirs.
 *
 * @param numero rang de l'avoir parmi ceux du mois, à partir de 1
 */
public record Avoir(UUID identifiant, IdentifiantEtablissement etablissement, MoisDeFacturation moisCorrige,
                    int numero, Montant montant, String motif, Instant emisLe, String emisPar) {

    public Avoir {
        if (identifiant == null || etablissement == null || moisCorrige == null || montant == null || emisLe == null
                || emisPar == null || emisPar.isBlank() || numero < 1) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.avoir-complet",
                    "Un avoir porte son établissement, son mois, son rang, son montant, sa date et son auteur.");
        }
        if (montant.estNul()) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.avoir-non-nul",
                    "Un avoir porte un montant supérieur à zéro.");
        }
        motif = motif == null ? "" : motif.strip();
        if (motif.isEmpty() || motif.length() > DeclarationDuTypeDeSuivi.MOTIF_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.avoir-motive",
                    "Un avoir se motive, en 500 caractères au plus.");
        }
    }

    /** Ce qu'émet l'exploitation : le montant à déduire et son motif. */
    public record Emission(UUID identifiant, Montant montant, String motif) {
    }

    /**
     * Émet un avoir sur ce relevé clos, à la suite de ceux déjà émis.
     *
     * @throws AvoirExcedentaire si les avoirs du mois dépasseraient son montant
     */
    public static Avoir emettre(ReleveClos releve, List<Avoir> dejaEmis, Emission emission,
                                Geste geste) {
        Montant deduit = total(dejaEmis).plus(emission.montant());
        if (deduit.compareTo(releve.totaux().montantTotal()) > 0) {
            throw new AvoirExcedentaire(releve.totaux().mois(), releve.totaux().montantTotal().moins(total(dejaEmis)));
        }
        return new Avoir(emission.identifiant(), releve.totaux().etablissement(), releve.totaux().mois(),
                dejaEmis.size() + 1, emission.montant(), emission.motif(), geste.le(), geste.par());
    }

    /** La somme de ces avoirs. */
    public static Montant total(List<Avoir> avoirs) {
        return avoirs.stream().map(Avoir::montant).reduce(Montant.ZERO, Montant::plus);
    }
}
