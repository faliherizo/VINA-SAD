package ca.vinaitsolution.telesoin.domain.partenaire;

/**
 * Une modification qui concerne un autre partenaire est arrivée au fil d'avis d'un partenaire (US-617, ADR-0218).
 * Ce n'est pas un refus à présenter : c'est un défaut de la source qui l'a produite, que le fil arrête plutôt que de
 * laisser un partenaire apprendre ce qui ne le concerne pas (critère 8.3, séparation stricte).
 */
public class AvisEtrangerAuPartenaire extends IllegalStateException {

    private final NatureDAvis nature;

    public AvisEtrangerAuPartenaire(NatureDAvis nature) {
        super("Une modification « " + nature + " » d'un autre partenaire ne s'avise pas à celui-ci.");
        this.nature = nature;
    }

    public NatureDAvis nature() {
        return nature;
    }
}
