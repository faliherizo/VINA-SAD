package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le dictionnaire de données lu dans le catalogue de la base (critère 11.3 du Devis, ADR-0034).
 *
 * <p>Même source et même périmètre que le dictionnaire de l'export complet ({@link ProducteurDePaquetZip}) :
 * les tables que l'export emporte, leurs colonnes exportées et leurs commentaires, puis ce que l'export
 * laisse et pourquoi. Deux dictionnaires ne peuvent donc pas se contredire.
 */
@Component
public class DictionnaireDeDonneesDuSchema implements DictionnaireDeDonnees {

    private final SchemaDeLaBase schema;

    public DictionnaireDeDonneesDuSchema(SchemaDeLaBase schema) {
        this.schema = schema;
    }

    @Override
    @Transactional(readOnly = true)
    public Contenu lire() {
        PerimetreDeLExport perimetre = new PerimetreDeLExport();
        return new Contenu(schema.versionDuSchema(), perimetre.selectionner(schema.tables()).stream()
                .map(table -> new Table(table.table().nom(), table.fichier(), table.portee(), table.table().description(),
                        table.table().colonnes().stream().map(colonne -> new Colonne(colonne.nom(), colonne.type(),
                                colonne.obligatoire(), colonne.description())).toList()))
                .toList(),
                perimetre.exclusions().stream().map(exclue -> new Exclusion(exclue.objet(), exclue.motif())).toList());
    }
}
