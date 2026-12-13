package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.donnees.ContenuDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.DossiersCliniquesDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.EnTeteDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FichierDuPaquet;
import ca.vinaitsolution.telesoin.domain.donnees.ProducteurDePaquet;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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
 * UTF-8 par table, le même en JSON Lines (Devis 22.2, ADR-0038), le dictionnaire des données et le
 * manifeste.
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
 * détruire. Toutes les tables sont lues dans une même transaction, au niveau d'isolation de la photographie que donne
 * le dialecte ({@link DialecteSql#isolationDeLaPhotographie()}) : lecture répétable sur PostgreSQL, instantané
 * ({@code SNAPSHOT}) sur SQL Server. Le paquet est une photographie cohérente, sans réponse orpheline d'un
 * questionnaire écrit pendant l'export, et elle ne retient aucun verrou qui ferait attendre les écritures des autres.
 *
 * <p>Une seule connexion à la fois : la photographie (les tables, les pièces jointes, la liste des usagers) se referme
 * avant que les dossiers FHIR ne se produisent, chacun dans sa propre transaction et sur sa propre connexion. Un dossier
 * produit se scelle au journal, sous le verrou de la tête de chaîne de l'établissement, que la photographie vient de
 * lire : sur SQL Server en lecture répétable, l'export attendait ainsi sa propre écriture, d'une connexion à l'autre,
 * sans que le SGBD n'y voie d'interblocage (ADR-0258, conséquences). Les dossiers lisaient déjà hors de la photographie;
 * ils portent sur ses usagers.
 *
 * <p>Classe de la couche SQL par SGBD (ADR-0229, ADR-0258), en JDBC générique à dessein : chaque table vient du
 * catalogue ({@link SchemaDeLaBase}), mappée par JPA ou non, et se lit colonne par colonne telle que la base la range.
 * Un export par le métamodèle JPA omettrait en silence les tables qu'aucune entité ne décrit, et ne lirait pas en flux.
 */
@Component
public class ProducteurDePaquetZip implements ProducteurDePaquet {

    /** Lignes ramenées par aller-retour : la base ne livre jamais toute une table d'un coup. */
    static final int LIGNES_PAR_LOT = 1_000;

    private final SchemaDeLaBase schema;
    private final NamedParameterJdbcTemplate lecture;
    private final TransactionTemplate transaction;
    private final PerimetreDeLExport perimetre = new PerimetreDeLExport();

    /**
     * Les contenus des pièces jointes (critère 3.7, ADR-0061) : lus à l'entrepôt, déchiffrés par la clé de
     * l'établissement et versés au paquet en clair, à côté de la table qui les décrit — l'organisme reçoit ses
     * documents lisibles, non des chiffrés qu'il ne pourrait ouvrir.
     */
    public record Contenus(EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement,
                           ScellementDesArchives scellement, DossiersCliniquesDuPaquet dossiers) {

        /**
         * Les pièces jointes seules, sans sceau ni dossier FHIR : réservé aux essais qui ne portent pas sur eux.
         */
        public Contenus(EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement) {
            this(entrepot, chiffrement, ScellementDesArchives.AUCUN, DossiersCliniquesDuPaquet.AUCUN);
        }
    }

    /** Le fichier des dossiers cliniques en FHIR R4 : un Bundle par usager, une ligne chacun (ADR-0113). */
    static final String DOSSIERS_FHIR = "fhir/dossiers.ndjson";
    /** Les dossiers qu'aucun Bundle ne rend, chacun avec sa raison : jamais tus. */
    static final String DOSSIERS_NON_PRODUITS = "fhir/dossiers-non-produits.ndjson";
    private static final com.fasterxml.jackson.databind.ObjectMapper JSON =
            new com.fasterxml.jackson.databind.ObjectMapper();

    private final Contenus contenus;
    private final DialecteSql dialecte;
    private final CloisonnementDeLaBase cloisonnement;

    /*
     * Six paramètres, au-delà du seuil de quatre : ce sont des collaborateurs injectés par Spring, chacun d'une nature
     * distincte (schéma, source, transactions, contenus, SGBD, cloisonnement); les grouper ne créerait qu'un sac sans
     * comportement.
     */
    @SuppressWarnings("java:S107")
    public ProducteurDePaquetZip(SchemaDeLaBase schema, DataSource source, PlatformTransactionManager transactions,
                                 Contenus contenus, DialecteSql dialecte, CloisonnementDeLaBase cloisonnement) {
        this.contenus = contenus;
        this.dialecte = dialecte;
        this.cloisonnement = cloisonnement;
        this.schema = schema;
        JdbcTemplate jdbc = new JdbcTemplate(source);
        jdbc.setFetchSize(LIGNES_PAR_LOT);
        this.lecture = new NamedParameterJdbcTemplate(jdbc);
        this.transaction = new TransactionTemplate(transactions, photographie(dialecte));
    }

    /*
     * Le niveau d'isolation du dialecte, porté tel quel : celui de SQL Server (SNAPSHOT) n'est pas une constante de
     * TransactionDefinition, que setIsolationLevel refuserait; le gestionnaire de transactions le pose sur la connexion
     * avant la transaction, et rend à la connexion son niveau d'avant.
     */
    static TransactionDefinition photographie(DialecteSql dialecte) {
        int isolation = dialecte.isolationDeLaPhotographie();
        return new TransactionDefinition() {
            @Override
            public int getIsolationLevel() {
                return isolation;
            }

            @Override
            public boolean isReadOnly() {
                return true;
            }
        };
    }

    @Override
    public ContenuDuPaquet produire(EnTeteDuPaquet entete, OutputStream destination) {
        Map<String, Object> parametres = parametres(entete);
        EmpreinteEnFlux archive = new EmpreinteEnFlux(destination);
        ZipOutputStream zip = new ZipOutputStream(archive, StandardCharsets.UTF_8);
        Archive cible = new Archive(zip, entete.produitA().toEpochMilli());
        Photographie photographie = transaction.execute(etat -> enFlux(() -> photographier(cible, entete, parametres)));
        return enFlux(() -> completer(cible, entete, photographie, archive));
    }

    /** Ce que la photographie a lu et écrit, sous une seule transaction. */
    private record Photographie(String version, List<PerimetreDeLExport.TableExportee> tables,
                                List<FichierDuPaquet> fichiers, List<UUID> usagers) {
    }

    /** Une écriture dans l'archive. */
    @FunctionalInterface
    private interface Ecriture<T> {
        T ecrire() throws IOException;
    }

    private static <T> T enFlux(Ecriture<T> ecriture) {
        try {
            return ecriture.ecrire();
        } catch (IOException echec) {
            throw new UncheckedIOException(echec);
        }
    }

    /* Les codes possédés ailleurs sont lus avant la photographie, sous leur propre contournement (ADR-0230). */
    private Map<String, Object> parametres(EnTeteDuPaquet entete) {
        return Map.of("etablissement", entete.etablissement().code(),
                PerimetreDeLExport.PROTOCOLES_D_AUTRES_ETABLISSEMENTS,
                CodesDesAutresEtablissements.protocoles(lecture, cloisonnement, entete.etablissement()),
                PerimetreDeLExport.QUESTIONNAIRES_D_AUTRES_ETABLISSEMENTS,
                CodesDesAutresEtablissements.questionnaires(lecture, cloisonnement, entete.etablissement()));
    }

    /** Les tables, en CSV et en JSON Lines, puis les pièces jointes, et les usagers dont produire le dossier. */
    private Photographie photographier(Archive cible, EnTeteDuPaquet entete, Map<String, Object> parametres)
            throws IOException {
        List<PerimetreDeLExport.TableExportee> tables = perimetre.selectionner(schema.tables());
        String version = schema.versionDuSchema();
        List<FichierDuPaquet> fichiers = new ArrayList<>();
        for (PerimetreDeLExport.TableExportee table : tables) {
            fichiers.add(ecrireLaTable(cible, table.fichier(), table, parametres, Format.CSV));
            fichiers.add(ecrireLaTable(cible, table.fichierJsonLignes(), table, parametres, Format.JSON_LIGNES));
        }
        fichiers.addAll(ecrireLesPiecesJointes(cible, entete));
        List<UUID> usagers = lecture.query("select identifiant from usager where etablissement = :etablissement "
                + "order by identifiant", Map.of("etablissement", entete.etablissement().code()),
                (ligne, rang) -> dialecte.lireUuid(ligne, "identifiant"));
        return new Photographie(version, tables, fichiers, usagers);
    }

    /** Hors de la photographie : les dossiers FHIR, le dictionnaire, le manifeste et son sceau. */
    private ContenuDuPaquet completer(Archive cible, EnTeteDuPaquet entete, Photographie photographie,
                                      EmpreinteEnFlux archive) throws IOException {
        List<FichierDuPaquet> fichiers = new ArrayList<>(photographie.fichiers());
        fichiers.addAll(ecrireLesDossiersFhir(cible, entete, photographie.usagers()));
        fichiers.add(cible.ajouter("dictionnaire.json",
                DescriptionDuPaquet.dictionnaireJson(photographie.tables(), perimetre.exclusions()), 0));
        DescriptionDuPaquet.ContenuTexte dictionnaire = DescriptionDuPaquet.dictionnaireCsv(photographie.tables());
        fichiers.add(cible.ajouter("dictionnaire.csv", dictionnaire.octets(), dictionnaire.lignes()));
        byte[] manifeste = DescriptionDuPaquet.manifeste(entete, photographie.version(), fichiers,
                perimetre.exclusions());
        fichiers.add(cible.ajouter("manifeste.json", manifeste, 0));
        // Le sceau scelle le manifeste, qui porte l'empreinte de chaque autre fichier : il n'y figure donc pas.
        for (Map.Entry<String, byte[]> sceau : SceauDuManifeste.fichiers(contenus.scellement()
                .sceller(entete.etablissement(), manifeste)).entrySet()) {
            fichiers.add(cible.ajouter(sceau.getKey(), sceau.getValue(), 0));
        }
        cible.zip().finish();
        archive.flush();
        return new ContenuDuPaquet(photographie.version(), fichiers, archive.empreinte(), archive.octets());
    }

    /** Une pièce jointe à verser au paquet, telle que sa table la décrit. */
    private record PieceJointeExportee(UUID identifiant, IdentifiantUsager usager, String nom) {
    }

    /** Chaque pièce jointe de l'établissement, en clair, sous « pieces-jointes/{usager}/{pièce}-{nom} ». */
    private List<FichierDuPaquet> ecrireLesPiecesJointes(Archive cible, EnTeteDuPaquet entete) throws IOException {
        List<FichierDuPaquet> fichiers = new ArrayList<>();
        List<PieceJointeExportee> pieces = lecture.query("select identifiant, usager_id, nom_du_fichier "
                + "from piece_jointe where etablissement = :etablissement order by usager_id, identifiant",
                Map.of("etablissement", entete.etablissement().code()), (ligne, rang) -> new PieceJointeExportee(
                        dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")), ligne.getString("nom_du_fichier")));
        for (PieceJointeExportee piece : pieces) {
            byte[] clair = contenus.chiffrement().dechiffrer(entete.etablissement(),
                    contenus.entrepot().lire(entete.etablissement(), piece.usager(), piece.identifiant()));
            fichiers.add(cible.ajouter("pieces-jointes/" + piece.usager().valeur() + "/" + piece.identifiant() + "-"
                    + piece.nom(), clair, 0));
        }
        return fichiers;
    }

    /**
     * Le dossier de chaque usager de l'établissement en Bundle FHIR R4, une ligne JSON par usager (NDJSON), par le même
     * producteur que l'export d'un dossier (ADR-0088, ADR-0113), pour chaque usager de la photographie. Aucun fichier
     * si aucun dossier n'est produit.
     */
    private List<FichierDuPaquet> ecrireLesDossiersFhir(Archive cible, EnTeteDuPaquet entete, List<UUID> usagers)
            throws IOException {
        java.io.ByteArrayOutputStream lignes = new java.io.ByteArrayOutputStream();
        java.io.ByteArrayOutputStream manques = new java.io.ByteArrayOutputStream();
        long nombre = 0;
        long manquants = 0;
        for (UUID usager : usagers) {
            try {
                java.util.Optional<byte[]> bundle = contenus.dossiers().bundleFhir(entete.etablissement(),
                        new IdentifiantUsager(usager), entete.produitPar());
                if (bundle.isPresent()) {
                    lignes.write(JSON.writeValueAsBytes(JSON.readTree(bundle.get())));
                    lignes.write('\n');
                    nombre++;
                }
            } catch (RegleMetierViolee | ModuleInactif illisible) {
                // Une fiche que le registre ne relit plus (NAM invalide…), ou un module inactif : dit, non tu, et le
                // reste suit.
                manques.write(JSON.writeValueAsBytes(Map.of("usager", usager.toString(), "raison",
                        illisible.getMessage())));
                manques.write('\n');
                manquants++;
            }
        }
        List<FichierDuPaquet> fichiers = new ArrayList<>();
        if (nombre > 0) {
            fichiers.add(cible.ajouter(DOSSIERS_FHIR, lignes.toByteArray(), nombre));
        }
        if (manquants > 0) {
            fichiers.add(cible.ajouter(DOSSIERS_NON_PRODUITS, manques.toByteArray(), manquants));
        }
        return fichiers;
    }

    /*
     * Chaque format relit la table : l'archive n'ouvre qu'un fichier à la fois, et garder la table en
     * mémoire pour l'écrire deux fois irait contre l'écriture en flux. La transaction de la photographie
     * garantit que les deux lectures voient la même base.
     */
    private FichierDuPaquet ecrireLaTable(Archive cible, String nom, PerimetreDeLExport.TableExportee table,
                                          Map<String, Object> parametres, Format format) throws IOException {
        EmpreinteEnFlux fichier = cible.ouvrir(nom);
        Writer redacteur = new BufferedWriter(new OutputStreamWriter(fichier, StandardCharsets.UTF_8));
        redacteur.write(format.entete(table.nomsDesColonnes()));
        LignesEcrites lignes = new LignesEcrites(redacteur, table.nomsDesColonnes(), format);
        lecture.query(table.requete(), parametres, lignes);
        redacteur.flush();
        return cible.fermer(nom, fichier, lignes.nombre);
    }

    /** Les deux formats de données du paquet : CSV pour le tableur, JSON Lines pour les types (ADR-0038). */
    enum Format {
        CSV {
            @Override
            String entete(List<String> colonnes) {
                return RedactionCsv.ligne(colonnes);
            }

            @Override
            String ligne(List<String> colonnes, List<Object> valeurs) {
                return RedactionCsv.ligne(valeurs.stream().map(RedactionCsv::texte).toList());
            }
        },
        JSON_LIGNES {
            @Override
            String entete(List<String> colonnes) {
                return "";
            }

            @Override
            String ligne(List<String> colonnes, List<Object> valeurs) {
                return RedactionJsonLignes.ligne(colonnes, valeurs);
            }
        };

        /** Ce qui précède les lignes de données : les noms des colonnes en CSV, rien en JSON Lines. */
        abstract String entete(List<String> colonnes);

        abstract String ligne(List<String> colonnes, List<Object> valeurs);
    }

    /** Écrit chaque ligne lue, au fil de la lecture. */
    static final class LignesEcrites implements RowCallbackHandler {

        private final Writer redacteur;
        private final List<String> colonnes;
        private final Format format;
        private long nombre;

        LignesEcrites(Writer redacteur, List<String> colonnes, Format format) {
            this.redacteur = redacteur;
            this.colonnes = colonnes;
            this.format = format;
        }

        @Override
        public void processRow(ResultSet ligne) throws SQLException {
            List<Object> valeurs = new ArrayList<>(colonnes.size());
            for (int colonne = 1; colonne <= colonnes.size(); colonne++) {
                valeurs.add(ligne.getObject(colonne));
            }
            try {
                redacteur.write(format.ligne(colonnes, valeurs));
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
