package ca.vinaitsolution.telesoin.infrastructure.donnees;

import java.util.List;

/**
 * Une table telle que le catalogue de la base la décrit : son nom, sa signification (commentaire
 * PostgreSQL) et ses colonnes, dans leur ordre de déclaration.
 *
 * @param description signification, vide si la table n'a pas de commentaire
 */
public record TableDuSchema(String nom, String description, List<ColonneDuSchema> colonnes) {

    /**
     * @param description signification, vide si la colonne n'a pas de commentaire
     */
    public record ColonneDuSchema(String nom, String type, boolean obligatoire, String description) {
    }

    public TableDuSchema {
        colonnes = List.copyOf(colonnes);
    }

    public boolean aLaColonne(String colonne) {
        return colonnes.stream().anyMatch(candidate -> candidate.nom().equals(colonne));
    }
}
