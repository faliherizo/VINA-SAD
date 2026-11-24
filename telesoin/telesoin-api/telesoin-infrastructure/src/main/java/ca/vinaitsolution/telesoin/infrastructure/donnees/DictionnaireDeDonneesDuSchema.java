package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.analytique.LecteurAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.NatureDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;
import java.util.List;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Le dictionnaire de données lu dans le catalogue de la base (critère 11.3 du Devis, ADR-0034 et ADR-0098).
 *
 * <p>Même source et même périmètre que le dictionnaire de l'export complet ({@link ProducteurDePaquetZip}) :
 * les tables que l'export emporte, leurs colonnes exportées et leurs commentaires, puis ce que l'export
 * laisse et pourquoi. Deux dictionnaires ne peuvent donc pas se contredire.
 *
 * <p>S'y ajoutent les vues du schéma {@code analytique} (ADR-0098), décrites par les mêmes commentaires : ce que lisent
 * un compte de lecture, le flux OData et le constructeur de rapports. C'est la liste blanche de ces trois
 * mécanismes; une vue ou une colonne qui n'y figure pas ne se lit par aucun d'eux.
 */
@Component
public class DictionnaireDeDonneesDuSchema implements DictionnaireDeDonnees {

    static final String PORTEE_ANALYTIQUE = "vue analytique pseudonymisée";

    private final SchemaDeLaBase schema;
    private final LecteurAnalytique analytique;

    public DictionnaireDeDonneesDuSchema(SchemaDeLaBase schema, LecteurAnalytique analytique) {
        this.schema = schema;
        this.analytique = analytique;
    }

    @Override
    @Transactional(readOnly = true)
    public Contenu lire() {
        PerimetreDeLExport perimetre = new PerimetreDeLExport();
        List<Table> exportees = perimetre.selectionner(schema.tables()).stream()
                .map(table -> new Table(table.table().nom(), table.fichier(), table.portee(), table.table().description(),
                        table.table().colonnes().stream().map(colonne -> new Colonne(colonne.nom(), colonne.type(),
                                colonne.obligatoire(), colonne.description())).toList()))
                .toList();
        return new Contenu(schema.versionDuSchema(), Stream.concat(exportees.stream(), vuesAnalytiques().stream())
                .toList(),
                perimetre.exclusions().stream().map(exclue -> new Exclusion(exclue.objet(), exclue.motif())).toList());
    }

    private List<Table> vuesAnalytiques() {
        return analytique.catalogue().vues().stream()
                .map(vue -> new Table("analytique." + vue.nom(), "/api/analytique/odata/" + vue.nom(), PORTEE_ANALYTIQUE,
                        vue.description(), vue.colonnes().stream().map(colonne -> new Colonne(colonne.nom(),
                                type(colonne.nature()), false, colonne.description())).toList()))
                .toList();
    }

    static String type(NatureDeColonne nature) {
        return switch (nature) {
            case TEXTE -> "texte";
            case NOMBRE -> "nombre";
            case DATE -> "date";
            case INSTANT -> "instant (UTC)";
            case BOOLEEN -> "booléen";
        };
    }
}
