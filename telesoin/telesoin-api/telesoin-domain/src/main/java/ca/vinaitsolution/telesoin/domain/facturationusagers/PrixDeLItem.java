package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le coût unitaire annuel d'un item du bordereau pour une année du contrat, et le volume que le bordereau y prévoit
 * (US-630, ADR-0250).
 *
 * @param annee  année du contrat, de 1 (la première) à {@value #DERNIERE_ANNEE} (options d'un an comprises)
 * @param volume volume annuel indicatif du bordereau, en unités (usagers ou utilisateurs), ou {@code null}
 */
public record PrixDeLItem(ItemDuBordereau item, int annee, Montant coutUnitaireAnnuel, Long volume) {

    /** Dix années fermes et options d'un an : au-delà, ce n'est plus le même contrat. */
    public static final int DERNIERE_ANNEE = 20;

    public PrixDeLItem {
        if (item == null || coutUnitaireAnnuel == null) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.prix-porte-item-et-cout",
                    "Un prix de la grille porte son item et son coût unitaire annuel.");
        }
        if (annee < 1 || annee > DERNIERE_ANNEE) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.annee-du-contrat-bornee",
                    "L'année du contrat va de 1 à 20.");
        }
        if (volume != null && volume < 0) {
            throw new RegleMetierViolee("refus.domaine.facturationusagers.volume-positif",
                    "Le volume prévu au bordereau est positif ou nul.");
        }
    }
}
