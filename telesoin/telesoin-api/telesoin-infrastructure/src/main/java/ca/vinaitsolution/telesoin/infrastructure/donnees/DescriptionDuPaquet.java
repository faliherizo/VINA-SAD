package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.SerializationFeature;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * Dictionnaire et manifeste du paquet (FONC-T07, ADR-0014, ADR-0038) : ce qui rend les fichiers de données
 * lisibles et vérifiables par l'organisme, sans le logiciel du fournisseur.
 *
 * <p>Le dictionnaire est donné deux fois, en JSON pour qui programme et en CSV pour qui ouvre un
 * tableur; il dit aussi ce que l'export laisse, et pourquoi. Le manifeste liste chaque fichier avec
 * son nombre de lignes et son empreinte SHA-256; il ne peut pas contenir la sienne, ni celle de
 * l'archive — celles-ci sont conservées par la plateforme et affichées à l'écran.
 */
final class DescriptionDuPaquet {

    /* Version 2 (ADR-0038) : chaque table est aussi donnée en JSON Lines, que le dictionnaire nomme. */
    static final String FORMAT = "telesoin-paquet-de-donnees/2";
    static final String CONVENTIONS = "CSV UTF-8 sans BOM, RFC 4180 : séparateur virgule, guillemets doublés, "
            + "fin de ligne CRLF; première ligne = noms des colonnes. Valeur absente = champ vide; chaîne "
            + "vide = \"\". Horodatages en ISO 8601, temps universel (UTC), sans indication de fuseau. "
            + "Décimaux avec point. Binaires en Base64. Les valeurs sont restituées telles quelles : "
            + "importer les colonnes en texte dans un tableur, qui interpréterait sinon certaines valeurs.";
    static final String CONVENTIONS_JSON_LIGNES = "JSON Lines (jsonlines.org) UTF-8 sans BOM : un objet JSON par "
            + "enregistrement et par ligne, fin de ligne LF; clés = noms des colonnes, toutes présentes, dans l'ordre "
            + "du dictionnaire. Types préservés : entiers et décimaux en nombres, booléens en booléens, valeur "
            + "absente = null, chaîne vide = \"\". Dates et horodatages en chaînes ISO 8601, temps universel (UTC), "
            + "sans indication de fuseau; binaires en Base64; identifiants en texte. Mêmes enregistrements que le "
            + "fichier CSV de la table.";

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().enable(SerializationFeature.INDENT_OUTPUT).build();

    record ColonneDecrite(String nom, String type, boolean obligatoire, String signification) {
    }

    record TableDecrite(String nom, String fichier, String fichierJsonLignes, String portee, String signification,
                        List<ColonneDecrite> colonnes) {
    }

    record Dictionnaire(String format, List<TableDecrite> tables, List<PerimetreDeLExport.Exclusion> exclusions) {
    }

    record FichierDecrit(String nom, long lignes, long octets, String sha256) {
    }

    record Manifeste(String format, String paquet, String etablissement, String produitA, String produitPar,
                     String versionDuSchema, String algorithmeDEmpreinte, String conventions,
                     String conventionsJsonLignes, List<FichierDecrit> fichiers, List<PerimetreDeLExport.Exclusion> exclusions) {
    }

    private DescriptionDuPaquet() {
    }

    static byte[] dictionnaireJson(List<PerimetreDeLExport.TableExportee> tables,
                                   List<PerimetreDeLExport.Exclusion> exclusions) {
        return json(new Dictionnaire(FORMAT, tables.stream().map(DescriptionDuPaquet::decrire).toList(),
                exclusions));
    }

    /** Une ligne par colonne exportée; rend aussi le nombre de lignes de données écrites. */
    static ContenuTexte dictionnaireCsv(List<PerimetreDeLExport.TableExportee> tables) {
        StringBuilder csv = new StringBuilder(RedactionCsv.ligne(
                List.of("table", "fichier", "fichier_json_lignes", "portee", "signification_table", "colonne",
                        "type", "obligatoire", "signification_colonne")));
        long lignes = 0;
        for (PerimetreDeLExport.TableExportee table : tables) {
            for (TableDuSchema.ColonneDuSchema colonne : table.table().colonnes()) {
                csv.append(RedactionCsv.ligne(List.of(table.table().nom(), table.fichier(),
                        table.fichierJsonLignes(), table.portee(),
                        table.table().description(), colonne.nom(), colonne.type(),
                        String.valueOf(colonne.obligatoire()), colonne.description())));
                lignes++;
            }
        }
        return new ContenuTexte(csv.toString().getBytes(StandardCharsets.UTF_8), lignes);
    }

    static byte[] manifeste(EnTeteDuPaquet entete, String versionDuSchema, List<FichierDuPaquet> fichiers,
                            List<PerimetreDeLExport.Exclusion> exclusions) {
        List<FichierDecrit> decrits = new ArrayList<>();
        fichiers.forEach(fichier -> decrits.add(new FichierDecrit(fichier.nom(), fichier.lignes(), fichier.octets(),
                fichier.empreinte().valeur())));
        return json(new Manifeste(FORMAT, entete.identifiant().toString(), entete.etablissement().code(),
                entete.produitA().toString(), entete.produitPar(), versionDuSchema, "SHA-256", CONVENTIONS,
                CONVENTIONS_JSON_LIGNES, decrits, exclusions));
    }

    record ContenuTexte(byte[] octets, long lignes) {
    }

    private static TableDecrite decrire(PerimetreDeLExport.TableExportee table) {
        return new TableDecrite(table.table().nom(), table.fichier(), table.fichierJsonLignes(), table.portee(),
                table.table().description(),
                table.table().colonnes().stream().map(colonne -> new ColonneDecrite(colonne.nom(), colonne.type(),
                        colonne.obligatoire(), colonne.description())).toList());
    }

    /* Visible des essais : le rattrapage imposé par Jackson y devient atteignable. */
    static byte[] json(Object contenu) {
        try {
            return JSON.writeValueAsBytes(contenu);
        } catch (JacksonException echec) {
            throw new IllegalStateException("Description du paquet impossible à écrire.", echec);
        }
    }
}
