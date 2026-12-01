package ca.vinaitsolution.telesoin.domain.chronologie;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une rubrique que l'export du dossier ne contient pas, nommée avec sa raison (critère 3.8, ADR-0054).
 *
 * @param code    le code de la rubrique ({@link RubriqueDuDossier}, ou {@link #CODE_PIECES_JOINTES})
 * @param libelle son libellé, tel que les écrans le montrent
 * @param raison  pourquoi elle n'y est pas
 */
public record RubriqueExclue(String code, String libelle, RaisonDExclusion raison) {

    /** Le code des pièces jointes du dossier, qui ne sont pas une rubrique de la chronologie (ADR-0130). */
    public static final String CODE_PIECES_JOINTES = "PIECES_JOINTES";

    public RubriqueExclue {
        if (code == null || code.isBlank() || libelle == null || libelle.isBlank() || raison == null) {
            throw new RegleMetierViolee("refus.domaine.chronologie.rubrique-exclue-export-nomme-code-libelle-raison",
                    "Une rubrique exclue de l'export nomme son code, son libellé et sa raison.");
        }
    }

    /** Les pièces jointes du dossier, exclues pour cette raison : l'export le dit plutôt que de les taire. */
    public static RubriqueExclue piecesJointes(RaisonDExclusion raison) {
        return new RubriqueExclue(CODE_PIECES_JOINTES, "Pièces jointes", raison);
    }

    public static RubriqueExclue de(RubriqueDuDossier rubrique, RaisonDExclusion raison) {
        return new RubriqueExclue(rubrique.name(), rubrique.libelle(), raison);
    }
}
