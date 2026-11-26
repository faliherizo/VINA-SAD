package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;

/**
 * Une ligne d'une facture de prestataire (critère 9.1, ADR-0067) : l'usager par son NAM, le jour du service, le service
 * par son code, la quantité dans l'unité du tarif, le montant facturé en cents, et l'unité que la facture déclare, si elle en déclare
 * une (ADR-0110).
 */
public record LigneDeFacture(int rang, String nam, LocalDate jour, String codeDeService, BigDecimal quantite,
                             long montantEnCents, Optional<UniteDeTarif> unite) {

    public LigneDeFacture(int rang, String nam, LocalDate jour, String codeDeService, BigDecimal quantite,
                          long montantEnCents) {
        this(rang, nam, jour, codeDeService, quantite, montantEnCents, Optional.empty());
    }

    public LigneDeFacture {
        if (rang < 1 || nam == null || nam.isBlank() || jour == null || codeDeService == null
                || codeDeService.isBlank() || quantite == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.ligne-facture-rang-nam-jour-service-quantite",
                    "Une ligne de facture a un rang, un NAM, un jour, un service et une quantité.");
        }
        if (quantite.signum() <= 0 || montantEnCents < 0) {
            throw new RegleMetierViolee("refus.domaine.facturation.ligne-facture-quantite-positive-montant-non",
                    "Une ligne de facture a une quantité positive et un montant non négatif.");
        }
    }

    /** Ce qui identifie un service facturé : l'usager, le jour, le service — deux fois facturé, c'est un doublon. */
    public String cle() {
        return nam + "|" + jour + "|" + codeDeService;
    }
}
