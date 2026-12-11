package ca.vinaitsolution.telesoin.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.donnees.CodesDesAutresEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.donnees.PerimetreDeLExport;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SchemaDeLaBase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

/**
 * Devis 22.2 (ADR-0038) — essai de réimport : relit les fichiers JSON Lines d'un paquet, les recharge
 * dans un schéma vierge de la même base, puis rapproche table par table ce qui a été rechargé de ce
 * que la base contient pour l'établissement.
 *
 * <p>Ce qui est rapproché, pour chaque table : l'empreinte SHA-256 du fichier avec celle du manifeste,
 * le nombre de lignes du fichier avec le manifeste et avec la base, et une empreinte du contenu —
 * l'agrégat MD5 des enregistrements, triés, dans leur forme textuelle PostgreSQL — calculée de part et
 * d'autre par la base elle-même. Les types se rechargent par {@code jsonb_populate_record}, qui lit
 * chaque valeur JSON dans le type de sa colonne : un nombre resté texte, un booléen mal lu ou un
 * horodatage décalé changeraient l'empreinte. Seuls les binaires, en Base64 dans le paquet, sont
 * convertis, comme l'indique le dictionnaire.
 */
public final class ReimportDuPaquet {

    private static final ObjectMapper JSON = new ObjectMapper();

    /**
     * Tables que l'export écrit lui-même, après avoir lu sa photographie : sa trace au journal (et la
     * tête de la chaîne) et la preuve du paquet. La base en compte donc davantage que le paquet; on y
     * vérifie que chaque enregistrement rechargé s'y trouve tel quel.
     */
    static final String TETE_DE_CHAINE = "journal_tete_de_chaine";
    static final Set<String> ECRITES_PAR_L_EXPORT = Set.of("journal_utilisation", TETE_DE_CHAINE,
            "paquet_de_donnees", "paquet_de_donnees_fichier");

    /**
     * Le rapprochement d'une table : ce que disent le manifeste, le fichier, la base et le réimport.
     *
     * @param absentsDeLaBase enregistrements rechargés introuvables, à l'identique, dans la base
     */
    public record Rapprochement(String table, long lignesAuManifeste, long lignesDuFichier, long lignesEnBase,
                                long lignesReimportees, boolean empreinteDuFichierConforme,
                                String empreinteEnBase, String empreinteReimportee, long absentsDeLaBase) {

        public boolean concorde() {
            boolean fichierFidele = empreinteDuFichierConforme && lignesAuManifeste == lignesDuFichier
                    && lignesDuFichier == lignesReimportees;
            if (TETE_DE_CHAINE.equals(table)) {
                // Une ligne par établissement, réécrite à chaque entrée du journal : celle du paquet est la
                // tête au moment de la photographie, que la trace de l'export a remplacée.
                return fichierFidele && lignesReimportees <= 1;
            }
            if (ECRITES_PAR_L_EXPORT.contains(table)) {
                return fichierFidele && absentsDeLaBase == 0 && lignesEnBase >= lignesReimportees;
            }
            return fichierFidele && absentsDeLaBase == 0 && lignesEnBase == lignesReimportees
                    && empreinteEnBase.equals(empreinteReimportee);
        }
    }

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate requetes;
    private final SchemaDeLaBase schema;
    private final ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase cloisonnement;

    public ReimportDuPaquet(JdbcTemplate jdbc, SchemaDeLaBase schema,
                            ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase cloisonnement) {
        this.jdbc = jdbc;
        this.requetes = new NamedParameterJdbcTemplate(jdbc);
        this.schema = schema;
        this.cloisonnement = cloisonnement;
    }

    /* Les paramètres de l'export lui-même : établissement et codes possédés ailleurs (ADR-0230). */
    private Map<String, Object> parametres(IdentifiantEtablissement etablissement) {
        return Map.of("etablissement", etablissement.code(), "protocolesDAutresEtablissements",
                CodesDesAutresEtablissements.protocoles(requetes, cloisonnement, etablissement),
                "questionnairesDAutresEtablissements",
                CodesDesAutresEtablissements.questionnaires(requetes, cloisonnement, etablissement));
    }

    /** Recharge le paquet dans un schéma jetable, rapproche chaque table, puis retire le schéma. */
    public List<Rapprochement> rapprocher(byte[] archive, IdentifiantEtablissement etablissement) throws IOException {
        Map<String, byte[]> paquet = decompresser(archive);
        Map<String, JsonNode> manifeste = new LinkedHashMap<>();
        JSON.readTree(paquet.get("manifeste.json")).get("fichiers")
                .forEach(fichier -> manifeste.put(fichier.get("nom").asText(), fichier));
        String bac = "reimport_" + UUID.randomUUID().toString().replace("-", "").substring(0, 12);
        jdbc.execute("create schema " + bac);
        try {
            List<Rapprochement> rapprochements = new ArrayList<>();
            Map<String, Object> parametres = parametres(etablissement);
            for (PerimetreDeLExport.TableExportee table : new PerimetreDeLExport().selectionner(schema.tables())) {
                rapprochements.add(rapprocher(table, paquet, manifeste, bac, parametres));
            }
            return rapprochements;
        } finally {
            jdbc.execute("drop schema " + bac + " cascade");
        }
    }

    private Rapprochement rapprocher(PerimetreDeLExport.TableExportee table, Map<String, byte[]> paquet,
                                     Map<String, JsonNode> manifeste, String bac,
                                     Map<String, Object> parametres) throws IOException {
        String nom = table.table().nom();
        byte[] fichier = paquet.get(table.fichierJsonLignes());
        JsonNode decrit = manifeste.get(table.fichierJsonLignes());
        String colonnes = table.nomsDesColonnes().stream().map(ReimportDuPaquet::cite).collect(Collectors.joining(", "));
        String source = "select " + colonnes + " from " + cite(nom) + " where " + table.filtre();
        // Structure seule (limit 0) : les paramètres liés y deviennent des littéraux neutres.
        jdbc.execute("create table " + bac + "." + cite(nom) + " as " + source.replace(":etablissement", "null")
                .replace(":protocolesDAutresEtablissements", "''").replace(":questionnairesDAutresEtablissements", "''")
                + " limit 0");
        List<String> binaires = table.table().colonnes().stream().filter(colonne -> colonne.type().equals("bytea"))
                .map(colonne -> colonne.nom()).toList();
        long lignesDuFichier = 0;
        for (String ligne : new String(fichier, StandardCharsets.UTF_8).split("\n")) {
            if (ligne.isEmpty()) {
                continue;
            }
            ObjectNode enregistrement = (ObjectNode) JSON.readTree(ligne);
            binaires.stream().filter(colonne -> enregistrement.hasNonNull(colonne)).forEach(colonne ->
                    enregistrement.put(colonne, "\\x" + HexFormat.of().formatHex(
                            Base64.getDecoder().decode(enregistrement.get(colonne).asText()))));
            jdbc.update("insert into " + bac + "." + cite(nom) + " select * from jsonb_populate_record(null::"
                    + bac + "." + cite(nom) + ", ?::jsonb)", JSON.writeValueAsString(enregistrement));
            lignesDuFichier++;
        }
        Map<String, Object> enBase = requetes.queryForMap(empreinte("(" + source + ")"), parametres);
        Map<String, Object> reimporte = jdbc.queryForMap(empreinte(bac + "." + cite(nom)));
        Long absents = requetes.queryForObject("select count(*) from (select * from " + bac + "." + cite(nom)
                + " except all " + source + ") t", parametres, Long.class);
        return new Rapprochement(nom, decrit.get("lignes").asLong(), lignesDuFichier,
                ((Number) enBase.get("lignes")).longValue(), ((Number) reimporte.get("lignes")).longValue(),
                sha256(fichier).equals(decrit.get("sha256").asText()),
                (String) enBase.get("empreinte"), (String) reimporte.get("empreinte"), absents);
    }

    private static String empreinte(String origine) {
        return "select count(*) as lignes, md5(coalesce(string_agg(t::text, E'\\n' order by t::text), '')) "
                + "as empreinte from " + origine + " t";
    }

    private static Map<String, byte[]> decompresser(byte[] archive) throws IOException {
        Map<String, byte[]> entrees = new LinkedHashMap<>();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(archive), StandardCharsets.UTF_8)) {
            for (ZipEntry entree = zip.getNextEntry(); entree != null; entree = zip.getNextEntry()) {
                entrees.put(entree.getName(), zip.readAllBytes());
            }
        }
        return entrees;
    }

    private static String sha256(byte[] octets) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }

    private static String cite(String identifiant) {
        return '"' + identifiant.replace("\"", "\"\"") + '"';
    }
}
