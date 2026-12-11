package ca.vinaitsolution.telesoin.domain.facturation;

/** Ce qu'une ligne facturée a de discordant avec l'autorisé et le réalisé (critère 9.1, ADR-0067). */
public enum EcartDeFacture {
    USAGER_INCONNU("Aucun usager de l'établissement ne porte ce NAM"),
    SERVICE_INCONNU("Code de service inconnu"),
    HORS_ENTENTE("Service hors de toute entente en vigueur avec le prestataire"),
    NON_AUTORISE("Aucun mandat du prestataire pour cet usager et ce service ce jour-là"),
    NON_REALISE("Aucun service réalisé pour cet usager, ce service et ce jour"),
    REALISE_HORS_MANDAT("Service réalisé ce jour-là, mais pas par le prestataire sous son mandat"),
    QUANTITE_EXCEDENTAIRE("Quantité facturée au-delà de la quantité réalisée"),
    TARIF_ABSENT("Aucun tarif en vigueur pour ce service"),
    MONTANT_HORS_TARIF("Montant différent de la quantité au tarif de l'entente"),
    UNITE_DIFFERENTE("Unité facturée différente de celle du tarif"),
    EN_DOUBLE("Service déjà facturé pour cet usager et ce jour");

    private final String enClair;

    EcartDeFacture(String enClair) {
        this.enClair = enClair;
    }

    public String enClair() {
        return enClair;
    }
}
