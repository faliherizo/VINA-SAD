package ca.vinaitsolution.telesoin.infrastructure.profil;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Iterator;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import org.springframework.stereotype.Component;

/**
 * Transforme un fichier envoyé par un navigateur en photo de profil utilisable.
 *
 * <p>Trois choses s'y jouent, et la deuxième est la plus importante :
 *
 * <ol>
 *   <li><strong>vérifier</strong> que le fichier est bien une image. Le type déclaré par le client
 *       est une affirmation, pas une preuve : seul le décodage l'établit. Ce qui ne se décode pas
 *       n'est pas stocké ;</li>
 *   <li><strong>effacer les métadonnées.</strong> Une photo prise au téléphone porte l'heure de la
 *       prise et, très souvent, les coordonnées GPS du lieu — c'est-à-dire le domicile de l'usager.
 *       Conserver le fichier tel quel reviendrait à publier son adresse à son entourage soignant
 *       sans qu'il l'ait jamais décidé. Le décodage suivi d'un ré-encodage ne conserve que les
 *       pixels ; aucun champ EXIF ne survit ;</li>
 *   <li><strong>borner la taille.</strong> Une photo de profil s'affiche dans une liste, à
 *       quarante-huit pixels. En conserver douze mégapixels coûterait de la bande passante à chaque
 *       ouverture d'écran, sur des connexions de domicile.</li>
 * </ol>
 *
 * <p>Le résultat est toujours du PNG : un seul format en sortie évite d'avoir à raisonner sur ce
 * que le navigateur a bien voulu envoyer, et la transparence des avatars découpés est préservée.
 */
@Component
public class NormalisateurDePhoto {

    /** Côté de la photo conservée. Deux fois la taille d'affichage, pour les écrans à forte densité. */
    static final int COTE = 256;

    /** Au-delà, on refuse avant même de décoder : décoder une image de 50 Mo est une attaque. */
    static final int OCTETS_RECUS_MAXIMUM = 8 * 1024 * 1024;

    /** Garde-fou contre les images « bombes » : peu d'octets, des dimensions démesurées. */
    static final int PIXELS_MAXIMUM = 50_000_000;

    public static final String TYPE_PRODUIT = "image/png";

    public record PhotoNormalisee(byte[] contenu, String typeMime) {
    }

    public PhotoNormalisee normaliser(byte[] recu) {
        if (recu == null || recu.length == 0) {
            throw new RegleMetierViolee("refus.infrastructure.profil.aucun-fichier-recu", "Aucun fichier reçu.");
        }
        if (recu.length > OCTETS_RECUS_MAXIMUM) {
            throw new RegleMetierViolee("refus.infrastructure.profil.fichier-depasse-mo",
                    "Le fichier dépasse {{octetsRecusMaximum}} Mo.",
                    ParametreDeRefus.texte("octetsRecusMaximum", String.valueOf(OCTETS_RECUS_MAXIMUM / (1024 * 1024))));
        }

        BufferedImage image = decoder(recu);
        BufferedImage carree = recadrerEtReduire(image);
        return new PhotoNormalisee(encoder(carree), TYPE_PRODUIT);
    }

    /**
     * Décode l'image, après avoir vérifié ses dimensions <strong>dans l'en-tête</strong>.
     *
     * <p>L'ordre compte : quelques kilo-octets peuvent déclarer des dizaines de milliers de pixels
     * de côté. Vérifier la taille après {@code ImageIO.read} laissait le décodage allouer d'abord
     * toute la mémoire que l'image prétend occuper — la garde arrivait après le dommage.
     */
    private static BufferedImage decoder(byte[] recu) {
        try (ImageInputStream flux = ImageIO.createImageInputStream(new ByteArrayInputStream(recu))) {
            Iterator<ImageReader> lecteurs = flux == null ? null : ImageIO.getImageReaders(flux);
            if (lecteurs == null || !lecteurs.hasNext()) {
                throw new RegleMetierViolee(
                        "refus.infrastructure.profil.fichier-image-choisissez-photo-format-jpeg-png", "Ce fichier n'est pas une image. Choisissez une photo au format JPEG ou PNG.");
            }
            ImageReader lecteur = lecteurs.next();
            try {
                lecteur.setInput(flux, true, true);
                if ((long) lecteur.getWidth(0) * lecteur.getHeight(0) > PIXELS_MAXIMUM) {
                    throw new RegleMetierViolee("refus.infrastructure.profil.image-trop-grande-etre-traitee",
                            "Cette image est trop grande pour être traitée.");
                }
                return lecteur.read(0);
            } finally {
                lecteur.dispose();
            }
        } catch (IOException | IllegalArgumentException | IllegalStateException illisible) {
            throw new RegleMetierViolee(
                    "refus.infrastructure.profil.fichier-image-plateforme-sache-lire-formats", "Ce fichier n'est pas une image que la plateforme sache lire. Formats "
                            + "acceptés : JPEG, PNG, GIF, BMP.");
        }
    }

    /**
     * Recadre au centre, puis réduit.
     *
     * <p>Le recadrage carré est fait ici plutôt qu'en CSS : une photo rognée à l'affichage reste
     * entière en base, et ressortirait entière de toute extraction. Ce qui n'est pas montré n'a pas
     * de raison d'être conservé.
     */
    private static BufferedImage recadrerEtReduire(BufferedImage source) {
        int cote = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - cote) / 2;
        int y = (source.getHeight() - cote) / 2;
        BufferedImage carree = source.getSubimage(x, y, cote, cote);

        BufferedImage reduite = new BufferedImage(COTE, COTE, BufferedImage.TYPE_INT_ARGB);
        Graphics2D dessin = reduite.createGraphics();
        try {
            dessin.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
                    RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            dessin.setRenderingHint(RenderingHints.KEY_RENDERING,
                    RenderingHints.VALUE_RENDER_QUALITY);
            dessin.drawImage(carree, 0, 0, COTE, COTE, null);
        } finally {
            dessin.dispose();
        }
        return reduite;
    }

    private static byte[] encoder(BufferedImage image) {
        ByteArrayOutputStream sortie = new ByteArrayOutputStream();
        try {
            if (!ImageIO.write(image, "png", sortie)) {
                throw new RegleMetierViolee("refus.infrastructure.profil.photo-pu-etre-re-encodee",
                        "La photo n'a pas pu être ré-encodée.");
            }
        } catch (IOException echec) {
            throw new RegleMetierViolee("refus.infrastructure.profil.photo-pu-etre-re-encodee",
                    "La photo n'a pas pu être ré-encodée.");
        }
        return sortie.toByteArray();
    }
}
