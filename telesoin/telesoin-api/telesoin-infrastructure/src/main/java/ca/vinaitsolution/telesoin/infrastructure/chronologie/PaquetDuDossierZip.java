package ca.vinaitsolution.telesoin.infrastructure.chronologie;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.PieceDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.ProducteurDuPaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.signature.ScellementDesArchives;
import ca.vinaitsolution.telesoin.infrastructure.donnees.SceauDuManifeste;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.springframework.stereotype.Component;

/**
 * Archive ZIP de l'export d'un dossier (critère 3.8, ADR-0054) :
 *
 * <ul>
 *   <li>{@code dossier.pdf} — le document lisible et imprimable;</li>
 *   <li>{@code rubriques/<rubrique>.json} — le contenu structuré de chaque rubrique incluse;</li>
 *   <li>{@code rubriques/pieces_jointes.json} et {@code pieces-jointes/<identifiant>-<nom>} — la description de
 *       chaque pièce jointe, et le contenu en clair de chacune qui n'a pas été retirée (ADR-0130);</li>
 *   <li>{@code manifeste.json} — l'origine (usager, établissement, date, auteur), le format d'archivage tel
 *       qu'il est, l'empreinte SHA-256 et la taille de chaque autre fichier, les rubriques incluses et
 *       celles exclues avec leur raison, et les limites connues de l'export.</li>
 * </ul>
 *
 * <p>Le manifeste est scellé par le fournisseur de signature de l'établissement (ADR-0113) :
 * {@code manifeste.sceau.json} et, s'il produit une signature CMS, {@code manifeste.p7s}.
 *
 * <p>Le manifeste ne peut pas contenir sa propre empreinte, ni celle de l'archive : celle-ci accompagne la
 * réponse et s'affiche à l'écran. Les entrées sont datées de l'export, non de l'horloge du serveur.
 *
 * <p><strong>Mémoire bornée</strong> (ADR-0130) : l'archive s'écrit dans une {@link ArchiveTemporaire} chiffrée, et
 * chaque pièce jointe y passe seule — lue, écrite, oubliée avant la suivante.
 */
@Component
public class PaquetDuDossierZip implements ProducteurDuPaquetDuDossier {

    static final String DOCUMENT = "dossier.pdf";
    static final String MANIFESTE = "manifeste.json";

    private final ScellementDesArchives scellement;

    /** Sans sceau : pour les essais qui ne portent pas sur lui. */
    public PaquetDuDossierZip() {
        this(ScellementDesArchives.AUCUN);
    }

    /** Le manifeste scellé par le fournisseur de signature de l'établissement (ADR-0113). */
    @org.springframework.beans.factory.annotation.Autowired
    public PaquetDuDossierZip(ScellementDesArchives scellement) {
        this.scellement = scellement;
    }

    @Override
    public FormatDuDossierExporte format() {
        return FormatDuDossierExporte.ARCHIVE;
    }

    @Override
    public PaquetDuDossier produire(DossierExporte dossier) {
        return ArchiveTemporaire.produire(nomDeFichier(dossier), sortie -> ecrire(dossier, sortie, scellement));
    }

    /* Visible des essais : une destination qui échoue rend le rattrapage atteignable. */
    static void ecrire(DossierExporte dossier, OutputStream destination) {
        ecrire(dossier, destination, ScellementDesArchives.AUCUN);
    }

    static void ecrire(DossierExporte dossier, OutputStream destination, ScellementDesArchives scellement) {
        long date = dossier.entete().produitLe().toInstant().toEpochMilli();
        try (ZipOutputStream zip = new ZipOutputStream(destination, StandardCharsets.UTF_8)) {
            List<DossierEnJson.Fichier> fichiers = new ArrayList<>();
            fichiers.add(ajouter(zip, date, DOCUMENT, DossierEnPdf.rendre(dossier)));
            for (DossierExporte.RubriqueExportee rubrique : dossier.incluses()) {
                fichiers.add(ajouter(zip, date, DossierEnJson.fichierDe(rubrique),
                        DossierEnJson.rubrique(dossier, rubrique)));
            }
            if (dossier.piecesJointes().isPresent()) {
                DossierExporte.PiecesJointes joint = dossier.piecesJointes().get();
                fichiers.add(ajouter(zip, date, DossierEnJson.FICHIER_DES_PIECES,
                        DossierEnJson.pieces(dossier, joint)));
                for (PieceDuDossier piece : joint.livrees()) {
                    fichiers.add(ajouter(zip, date, piece.cheminDansLArchive(), joint.contenu(piece)));
                }
            }
            byte[] manifeste = DossierEnJson.manifeste(dossier, fichiers);
            ajouter(zip, date, MANIFESTE, manifeste);
            for (Map.Entry<String, byte[]> sceau : SceauDuManifeste.fichiers(scellement.sceller(
                    dossier.entete().etablissement(), manifeste)).entrySet()) {
                ajouter(zip, date, sceau.getKey(), sceau.getValue());
            }
        } catch (IOException echec) {
            throw new UncheckedIOException("Archive du dossier impossible à écrire.", echec);
        }
    }

    /** Sans nom ni NAM : l'identifiant du registre et le jour de l'export, au calendrier de l'établissement. */
    static String nomDeFichier(DossierExporte dossier) {
        return "dossier-%s-%s.zip".formatted(dossier.entete().usager().identifiant().valeur(),
                dossier.entete().produitLe().toLocalDate());
    }

    private static DossierEnJson.Fichier ajouter(ZipOutputStream zip, long date, String nom, byte[] contenu)
            throws IOException {
        ZipEntry entree = new ZipEntry(nom);
        entree.setTime(date);
        zip.putNextEntry(entree);
        zip.write(contenu);
        zip.closeEntry();
        return new DossierEnJson.Fichier(nom, contenu.length, sha256(contenu));
    }

    static String sha256(byte[] contenu) {
        return HexFormat.of().formatHex(condensat("SHA-256").digest(contenu));
    }

    /*
     * L'algorithme est un paramètre pour une seule raison, comme dans EmpreinteEnFlux : le rattrapage imposé
     * par MessageDigest devient atteignable par un essai.
     */
    static MessageDigest condensat(String algorithme) {
        try {
            return MessageDigest.getInstance(algorithme);
        } catch (NoSuchAlgorithmException absent) {
            // Toute JVM conforme fournit SHA-256 : son absence est une installation défectueuse.
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme),
                    absent);
        }
    }
}
