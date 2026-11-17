package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.sql.DataSource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Paquet de réversibilité au format ouvert (ADR-0014) : une archive ZIP contenant un fichier CSV
 * UTF-8 par table, le dictionnaire des données et le manifeste.
 *
 * <p>Pourquoi CSV par table, et non une copie de la base ({@code pg_dump}) : une copie ne se lit
 * qu'avec PostgreSQL et le schéma du fournisseur, et contiendrait les autres établissements de la
 * base partagée. Le CSV s'ouvre partout, se recharge dans n'importe quel système, et une table par
 * fichier garde le modèle relationnel que le dictionnaire décrit.
 *
 * <p>Synchrone, en flux : chaque ligne lue est aussitôt écrite dans l'archive, compressée et envoyée;
 * rien ne s'accumule en mémoire ni sur disque. Des centaines de milliers de lignes font quelques
 * dizaines de mégaoctets compressés, soit moins d'une minute d'écriture — sans file de tâches ni
 * fichier temporaire, qui serait une copie de plus des renseignements de santé à protéger et à
 * détruire. Toutes les tables sont lues dans une même transaction en lecture répétable : le paquet
 * est une photographie cohérente, sans réponse orpheline d'un questionnaire écrit pendant l'export.
 */
@Component
public class ProducteurDePaquetZip implements ProducteurDePaquet {

    /** Lignes ramenées par aller-retour : la base ne livre jamais toute une table d'un coup. */
    static final int LIGNES_PAR_LOT = 1_000;

    private final SchemaDeLaBase schema;
    private final NamedParameterJdbcTemplate lecture;
    private final TransactionTemplate transaction;
    private final PerimetreDeLExport perimetre = new PerimetreDeLExport();

    public ProducteurDePaquetZip(SchemaDeLaBase schema, DataSource source, PlatformTransactionManager transactions) {
        this.schema = schema;
        JdbcTemplate jdbc = new JdbcTemplate(source);
        jdbc.setFetchSize(LIGNES_PAR_LOT);
        this.lecture = new NamedParameterJdbcTemplate(jdbc);
        this.transaction = new TransactionTemplate(transactions);
        this.transaction.setReadOnly(true);
        this.transaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
    }

    @Override
    public ContenuDuPaquet produire(EnTeteDuPaquet entete, OutputStream destination) {
        return transaction.execute(etat -> {
            try {
                return ecrire(entete, destination);
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
        });
    }

    private ContenuDuPaquet ecrire(EnTeteDuPaquet entete, OutputStream destination) throws IOException {
        List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(schema.tables());
        String version = schema.versionDuSchema();
        EmpreinteEnFlux archive = new EmpreinteEnFlux(destination);
        ZipOutputStream zip = new ZipOutputStream(archive, StandardCharsets.UTF_8);
        Archive cible = new Archive(zip, entete.produitA().toEpochMilli());
        List<FichierDuPaquet> fichiers = new ArrayList<>();
        for (PerimetreDeLExport.TableExportee table : tables) {
            fichiers.add(ecrireLaTable(cible, table, entete));
        }
        fichiers.add(cible.ajouter("dictionnaire.json",
                DescriptionDuPaquet.dictionnaireJson(tables, perimetre.exclusions()), 0));
        DescriptionDuPaquet.ContenuTexte dictionnaire = DescriptionDuPaquet.dictionnaireCsv(tables);
        fichiers.add(cible.ajouter("dictionnaire.csv", dictionnaire.octets(), dictionnaire.lignes()));
        fichiers.add(cible.ajouter("manifeste.json",
                DescriptionDuPaquet.manifeste(entete, version, fichiers, perimetre.exclusions()), 0));
        zip.finish();
        archive.flush();
        return new ContenuDuPaquet(version, fichiers, archive.empreinte(), archive.octets());
    }

    private FichierDuPaquet ecrireLaTable(Archive cible, PerimetreDeLExport.TableExportee table,
                                          EnTeteDuPaquet entete) throws IOException {
        EmpreinteEnFlux fichier = cible.ouvrir(table.fichier());
        Writer redacteur = new BufferedWriter(new OutputStreamWriter(fichier, StandardCharsets.UTF_8));
        redacteur.write(RedactionCsv.ligne(table.nomsDesColonnes()));
        LignesEcrites lignes = new LignesEcrites(redacteur, table.nomsDesColonnes().size());
        lecture.query(table.requete(), Map.of("etablissement", entete.etablissement().code()), lignes);
        redacteur.flush();
        return cible.fermer(table.fichier(), fichier, lignes.nombre);
    }

    /** Écrit chaque ligne lue, au fil de la lecture. */
    static final class LignesEcrites implements RowCallbackHandler {

        private final Writer redacteur;
        private final int colonnes;
        private long nombre;

        LignesEcrites(Writer redacteur, int colonnes) {
            this.redacteur = redacteur;
            this.colonnes = colonnes;
        }

        @Override
        public void processRow(ResultSet ligne) throws SQLException {
            List<String> valeurs = new ArrayList<>(colonnes);
            for (int colonne = 1; colonne <= colonnes; colonne++) {
                valeurs.add(RedactionCsv.texte(ligne.getObject(colonne)));
            }
            try {
                redacteur.write(RedactionCsv.ligne(valeurs));
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
            nombre++;
        }
    }

    /**
     * Les entrées de l'archive, datées de la production du paquet plutôt que de l'horloge du
     * serveur : l'archive dit d'elle-même quand elle a été produite.
     */
    private record Archive(ZipOutputStream zip, long date) {

        EmpreinteEnFlux ouvrir(String nom) throws IOException {
            ZipEntry entree = new ZipEntry(nom);
            entree.setTime(date);
            zip.putNextEntry(entree);
            return new EmpreinteEnFlux(zip);
        }

        FichierDuPaquet fermer(String nom, EmpreinteEnFlux fichier, long lignes) throws IOException {
            fichier.flush();
            zip.closeEntry();
            return new FichierDuPaquet(nom, lignes, fichier.octets(), fichier.empreinte());
        }

        FichierDuPaquet ajouter(String nom, byte[] contenu, long lignes) throws IOException {
            EmpreinteEnFlux fichier = ouvrir(nom);
            fichier.write(contenu);
            return fermer(nom, fichier, lignes);
        }
    }
}
