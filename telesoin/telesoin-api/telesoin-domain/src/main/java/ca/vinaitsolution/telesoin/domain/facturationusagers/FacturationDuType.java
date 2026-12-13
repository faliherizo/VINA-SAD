package ca.vinaitsolution.telesoin.domain.facturationusagers;

/**
 * Ce que le relevé facture pour un type de suivi (US-630, ADR-0250).
 *
 * @param coutUnitaireAnnuel coût de l'item pour l'année du contrat, ou {@code null} s'il n'est pas à la grille
 * @param montant            facturables × coût ÷ 12, ou {@code null} sans coût ou sous le modèle par utilisateur
 */
public record FacturationDuType(TypeDeSuivi type, int facturables, Montant coutUnitaireAnnuel, Montant montant,
                                CumulAuVolume cumul) {
}
