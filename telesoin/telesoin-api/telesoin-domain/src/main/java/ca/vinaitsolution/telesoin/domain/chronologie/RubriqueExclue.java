package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une rubrique que l'export du dossier ne contient pas, nommée avec sa raison (critère 3.8, ADR-0054).
 *
 * @param code    le code de la rubrique ({@link RubriqueDuDossier}, ou {@link #PIECES_JOINTES})
 * @param libelle son libellé, tel que les écrans le montrent
 * @param raison  pourquoi elle n'y est pas
 */
public record RubriqueExclue(String code, String libelle, RaisonDExclusion raison) {

    /**
     * Les pièces jointes du dossier : l'application n'en tient aucune tant que le chiffrement au repos des
     * documents n'est pas en place (lot B3). L'export le dit plutôt que de les taire.
     */
    public static final RubriqueExclue PIECES_JOINTES = new RubriqueExclue("PIECES_JOINTES", "Pièces jointes",
            RaisonDExclusion.NON_TENUE);

    public RubriqueExclue {
        if (code == null || code.isBlank() || libelle == null || libelle.isBlank() || raison == null) {
            throw new RegleMetierViolee("Une rubrique exclue de l'export nomme son code, son libellé et sa raison.");
        }
    }

    public static RubriqueExclue de(RubriqueDuDossier rubrique, RaisonDExclusion raison) {
        return new RubriqueExclue(rubrique.name(), rubrique.libelle(), raison);
    }
}
