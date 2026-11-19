package ca.vinaitsolution.telesoin.domain.rapport;

import java.util.List;

/**
 * Port du dictionnaire de données de l'établissement (critère 11.3 du Devis, ADR-0034; FONC-T07).
 *
 * <p>Le même que celui remis dans l'export complet : tiré des commentaires de la base, il décrit chaque
 * table exportée et chacune de ses colonnes, avec la portée de l'export et ce qu'il laisse. Il ne contient
 * aucune donnée, seulement des noms et des significations.
 */
public interface DictionnaireDeDonnees {

    /** Une colonne : son nom, son type en base, si elle est obligatoire et ce qu'elle signifie. */
    record Colonne(String nom, String type, boolean obligatoire, String signification) {
    }

    /** Une table exportée, son fichier dans le paquet, sa portée et ses colonnes. */
    record Table(String nom, String fichier, String portee, String signification, List<Colonne> colonnes) {

        public Table {
            colonnes = List.copyOf(colonnes);
        }
    }

    /** Ce que l'export laisse, et pourquoi. */
    record Exclusion(String objet, String motif) {
    }

    /** Le dictionnaire entier, et la version du schéma qu'il décrit. */
    record Contenu(String versionDuSchema, List<Table> tables, List<Exclusion> exclusions) {

        public Contenu {
            tables = List.copyOf(tables);
            exclusions = List.copyOf(exclusions);
        }
    }

    Contenu lire();
}
