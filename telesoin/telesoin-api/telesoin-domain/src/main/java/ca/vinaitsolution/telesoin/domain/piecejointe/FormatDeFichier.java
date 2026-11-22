package ca.vinaitsolution.telesoin.domain.piecejointe;

import java.util.Arrays;
import java.util.Optional;

/**
 * Les formats de fichier qu'une pièce jointe peut avoir (critère 3.7, ADR-0061), reconnus à leurs premiers octets et
 * non au type que le navigateur déclare : un fichier exécutable renommé « photo.jpg » est refusé.
 */
public enum FormatDeFichier {
    PDF("application/pdf", Famille.DOCUMENTS, new byte[] {'%', 'P', 'D', 'F', '-'}),
    JPEG("image/jpeg", Famille.PHOTOS, new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("image/png", Famille.PHOTOS, new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A}),
    MP3("audio/mpeg", Famille.MEDIAS, new byte[] {'I', 'D', '3'}),
    MP4("video/mp4", Famille.MEDIAS, null);

    /** Les familles qu'une catégorie accepte, par l'attribut « formats » du référentiel. */
    public enum Famille {
        DOCUMENTS, PHOTOS, MEDIAS
    }

    private static final byte[] BOITE_MP4 = {'f', 't', 'y', 'p'};

    private final String typeDuContenu;
    private final Famille famille;
    private final byte[] signature;

    FormatDeFichier(String typeDuContenu, Famille famille, byte[] signature) {
        this.typeDuContenu = typeDuContenu;
        this.famille = famille;
        this.signature = signature;
    }

    public String typeDuContenu() {
        return typeDuContenu;
    }

    public Famille famille() {
        return famille;
    }

    /** Le format que révèlent les premiers octets du contenu; aucun s'il n'est pas reconnu. */
    public static Optional<FormatDeFichier> reconnaitre(byte[] contenu) {
        if (contenu == null) {
            return Optional.empty();
        }
        for (FormatDeFichier format : values()) {
            if (format.signature != null && commencePar(contenu, 0, format.signature)) {
                return Optional.of(format);
            }
        }
        // Un MP4 commence par la taille de sa première boîte (4 octets), puis « ftyp ».
        return commencePar(contenu, 4, BOITE_MP4) ? Optional.of(MP4) : Optional.empty();
    }

    private static boolean commencePar(byte[] contenu, int decalage, byte[] attendu) {
        return contenu.length >= decalage + attendu.length
                && Arrays.equals(contenu, decalage, decalage + attendu.length, attendu, 0, attendu.length);
    }
}
