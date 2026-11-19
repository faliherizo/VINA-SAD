package ca.vinaitsolution.telesoin.domain.rapport;

/**
 * À qui une vue de rapport enregistrée est montrée (critère 11.2 du Devis, ADR-0034).
 *
 * <p>Fermée et codée : chaque portée est une règle de visibilité que {@link VueEnregistree#estVisiblePar}
 * vérifie. Partager une vue ne partage que ses <em>paramètres</em> — rapport, période, filtres, tri —,
 * jamais un résultat : celui qui l'ouvre produit le rapport sous ses propres droits.
 */
public enum PorteeDuPartage {
    /** Seule la personne qui l'a enregistrée la voit. */
    PERSONNELLE,
    /** Les membres d'une équipe active nommée la voient. */
    EQUIPE,
    /** Toute personne de l'établissement qui peut consulter les rapports la voit. */
    ETABLISSEMENT
}
