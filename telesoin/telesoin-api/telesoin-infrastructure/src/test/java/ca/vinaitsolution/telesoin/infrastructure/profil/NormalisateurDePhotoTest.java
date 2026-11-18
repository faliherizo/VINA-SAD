package ca.vinaitsolution.telesoin.infrastructure.profil;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.awt.image.RenderedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Normalisation d'une photo de profil.
 *
 * <p>Le test qui compte est celui des <strong>métadonnées</strong>. Une photo prise au téléphone
 * porte l'heure et, très souvent, les coordonnées GPS du lieu de la prise — c'est-à-dire le domicile
 * de l'usager. Conserver le fichier tel quel reviendrait à publier son adresse à son entourage
 * soignant sans qu'il l'ait décidé. Le défaut serait invisible : la photo s'afficherait
 * parfaitement, et personne ne remarquerait ce qui voyage avec elle.
 */
@DisplayName("Photo de profil")
class NormalisateurDePhotoTest {

    private final NormalisateurDePhoto normalisateur = new NormalisateurDePhoto();

    private static byte[] imageJpeg(int largeur, int hauteur) throws IOException {
        BufferedImage image = new BufferedImage(largeur, hauteur, BufferedImage.TYPE_INT_RGB);
        Graphics2D dessin = image.createGraphics();
        dessin.setColor(Color.BLUE);
        dessin.fillRect(0, 0, largeur, hauteur);
        dessin.dispose();

        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", sortie);
        return sortie.toByteArray();
    }

    @Test
    @DisplayName("produit une image carrée, à taille d'affichage")
    void recadreEtReduit() throws IOException {
        NormalisateurDePhoto.PhotoNormalisee photo =
                normalisateur.normaliser(imageJpeg(1200, 800));

        BufferedImage produite = ImageIO.read(new ByteArrayInputStream(photo.contenu()));
        assertThat(produite.getWidth()).isEqualTo(NormalisateurDePhoto.COTE);
        assertThat(produite.getHeight()).isEqualTo(NormalisateurDePhoto.COTE);
        assertThat(photo.typeMime()).isEqualTo(NormalisateurDePhoto.TYPE_PRODUIT);
    }

    @Test
    @DisplayName("n'emporte aucune métadonnée du fichier d'origine")
    void effaceLesMetadonnees() throws IOException {
        // Un marqueur inséré dans le flux JPEG tient lieu des champs EXIF : ce qui compte est
        // qu'aucun octet du fichier d'origine ne se retrouve dans le fichier conservé.
        byte[] origine = imageJpeg(600, 600);
        byte[] marque = new byte[origine.length + 32];
        System.arraycopy(origine, 0, marque, 0, origine.length);
        System.arraycopy("GPS:45.50,-73.56;DOMICILE".getBytes(StandardCharsets.ISO_8859_1), 0,
                marque, origine.length, 25);

        NormalisateurDePhoto.PhotoNormalisee photo = normalisateur.normaliser(marque);

        String contenu = new String(photo.contenu(), StandardCharsets.ISO_8859_1);
        assertThat(contenu)
                .as("les coordonnées de prise de vue ne doivent jamais survivre au traitement")
                .doesNotContain("GPS:")
                .doesNotContain("DOMICILE");
    }

    @Test
    @DisplayName("refuse ce qui n'est pas une image, quel que soit le nom du fichier")
    void refuseUnFichierQuelconque() {
        byte[] fauxFichier = "Ceci n'est pas une image, mais le client a dit que si."
                .getBytes(StandardCharsets.UTF_8);

        // Un type d'envoi est une déclaration du client, jamais une preuve : seul le décodage
        // établit qu'il s'agissait d'une image.
        assertThatThrownBy(() -> normalisateur.normaliser(fauxFichier))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("image");
    }

    @Test
    @DisplayName("refuse un fichier démesuré avant même de le décoder")
    void refuseUnFichierDemesure() {
        byte[] enorme = new byte[NormalisateurDePhoto.OCTETS_RECUS_MAXIMUM + 1];

        // Décoder une image de cinquante mégaoctets pour découvrir qu'elle est trop grande est
        // exactement ce qu'une attaque par épuisement recherche.
        assertThatThrownBy(() -> normalisateur.normaliser(enorme))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("Mo");
    }

    @Test
    @DisplayName("refuse un fichier vide")
    void refuseUnFichierVide() {
        assertThatThrownBy(() -> normalisateur.normaliser(new byte[0]))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("tient largement sous la taille maximale du domaine")
    void resteLeger() throws IOException {
        NormalisateurDePhoto.PhotoNormalisee photo = normalisateur.normaliser(imageJpeg(4000, 3000));

        // La photo s'affiche dans une liste, sur des connexions de domicile : douze mégapixels
        // conservés coûteraient de la bande passante à chaque ouverture d'écran.
        assertThat(photo.contenu().length)
                .isLessThan(ca.vinaitsolution.telesoin.domain.profil.ProfilUtilisateur.OCTETS_MAXIMUM);
    }

    /**
     * Fabrique un PNG réduit à sa signature et à son en-tête IHDR : de quoi déclarer des
     * dimensions sans fournir les pixels.
     */
    private static byte[] enTetePng(int largeur, int hauteur) {
        java.nio.ByteBuffer ihdr = java.nio.ByteBuffer.allocate(17);
        ihdr.put("IHDR".getBytes(java.nio.charset.StandardCharsets.US_ASCII))
                .putInt(largeur).putInt(hauteur)
                .put((byte) 8).put((byte) 2).put((byte) 0).put((byte) 0).put((byte) 0);
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(ihdr.array());
        return java.nio.ByteBuffer.allocate(8 + 4 + 17 + 4)
                .put(new byte[] {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'})
                .putInt(13).put(ihdr.array()).putInt((int) crc.getValue())
                .array();
    }

    @Test
    @DisplayName("refuse une image qui déclare trop de pixels, sans la décoder")
    void refuseUneBombeDeDecompression() {
        // 10 000 × 10 000 = 100 millions de pixels déclarés dans 33 octets : décoder d'abord
        // allouerait des centaines de mégaoctets avant tout contrôle.
        byte[] bombe = enTetePng(10_000, 10_000);

        assertThatThrownBy(() -> normalisateur.normaliser(bombe))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("trop grande");
    }

    @Test
    @DisplayName("refuse une image tronquée comme illisible")
    void refuseUneImageTronquee() {
        byte[] tronquee = enTetePng(10, 10);

        assertThatThrownBy(() -> normalisateur.normaliser(tronquee))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("sache lire");
    }

    /*
     * Ré-encodage impossible.
     *
     * Le lecteur PNG du JDK est toujours présent et l'écriture se fait en mémoire : ces deux
     * chemins ne se rencontrent que sur une plateforme amputée de ses greffons d'image. La
     * décision vérifiée est qu'on n'enregistre alors rien : sans le contrôle du booléen rendu par
     * ImageIO, le flux resté vide deviendrait une photo de zéro octet, acceptée puis affichée comme
     * une image cassée sur le dossier de la personne.
     *
     * Seule l'écriture est substituée (les autres méthodes d'ImageIO restent réelles), et la
     * substitution ne vaut que pour le fil courant.
     */

    @Test
    @DisplayName("refuse plutôt que d'enregistrer une photo vide quand aucun encodeur PNG n'accepte l'image")
    void refuseSansEncodeurPng() throws IOException {
        byte[] photo = imageJpeg(400, 300);
        try (MockedStatic<ImageIO> imageIo = Mockito.mockStatic(ImageIO.class, Mockito.CALLS_REAL_METHODS)) {
            imageIo.when(() -> ImageIO.write(any(RenderedImage.class), eq("png"), any(OutputStream.class)))
                    .thenReturn(false);

            assertThatThrownBy(() -> normalisateur.normaliser(photo))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("La photo n'a pas pu être ré-encodée.");
        }
    }

    @Test
    @DisplayName("traduit un échec d'écriture en refus métier, sans laisser fuir l'erreur technique")
    void refuseSurEchecDEcriture() throws IOException {
        byte[] photo = imageJpeg(400, 300);
        try (MockedStatic<ImageIO> imageIo = Mockito.mockStatic(ImageIO.class, Mockito.CALLS_REAL_METHODS)) {
            imageIo.when(() -> ImageIO.write(any(RenderedImage.class), eq("png"), any(OutputStream.class)))
                    .thenThrow(new IOException("cache disque inaccessible"));

            assertThatThrownBy(() -> normalisateur.normaliser(photo))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessage("La photo n'a pas pu être ré-encodée.");
        }
    }
}
