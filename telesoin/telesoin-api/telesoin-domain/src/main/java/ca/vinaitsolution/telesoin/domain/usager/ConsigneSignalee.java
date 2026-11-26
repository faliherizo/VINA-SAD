package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une consigne de sécurité en vigueur, telle que la signalent l'agenda et le suivi des interventions (critère
 * 3.5 du Devis, ADR-0051) : sa catégorie en toutes lettres et son texte. Une copie, livrée par le port
 * {@link ConsignesEnVigueur} — ces vues ne lisent pas les consignes elles-mêmes.
 *
 * @param categorie le libellé de la catégorie (référentiel {@code categorie-de-consigne-de-securite})
 */
public record ConsigneSignalee(String categorie, String texte) {

    public ConsigneSignalee {
        if (categorie == null || categorie.isBlank() || texte == null || texte.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.usager.consigne-signalee-dit-sa-categorie-son-texte",
                    "Une consigne signalée dit sa catégorie et son texte.");
        }
    }
}
