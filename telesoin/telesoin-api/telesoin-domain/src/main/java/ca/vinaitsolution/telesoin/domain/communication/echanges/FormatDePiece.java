package ca.vinaitsolution.telesoin.domain.communication.echanges;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;

/**
 * Les formats qu'une pièce d'échange peut avoir, reconnus à leur contenu et non à leur nom (ADR-0182) : un fichier
 * renommé en « .pdf » ne devient pas un PDF. Chaque format est lu par le code; ce n'est pas une liste de
 * l'établissement.
 */
public enum FormatDePiece {
    PDF("application/pdf", new byte[]{'%', 'P', 'D', 'F', '-'}),
    PNG("image/png", new byte[]{(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n'}),
    JPEG("image/jpeg", new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    /** Texte brut en UTF-8, sans caractère nul : une note, un compte rendu copié. */
    TEXTE("text/plain; charset=UTF-8", new byte[0]);

    private final String typeDuContenu;
    private final byte[] signature;

    FormatDePiece(String typeDuContenu, byte[] signature) {
        this.typeDuContenu = typeDuContenu;
        this.signature = signature;
    }

    public String typeDuContenu() {
        return typeDuContenu;
    }

    /** Le format de ce contenu, s'il est l'un de ceux qui s'échangent. */
    public static Optional<FormatDePiece> reconnaitre(byte[] contenu) {
        if (contenu == null || contenu.length == 0) {
            return Optional.empty();
        }
        Optional<FormatDePiece> signe = Arrays.stream(values())
                .filter(format -> format.signature.length > 0 && commencePar(contenu, format.signature)).findFirst();
        return signe.isPresent() ? signe : Optional.of(TEXTE).filter(texte -> estDuTexte(contenu));
    }

    private static boolean commencePar(byte[] contenu, byte[] signature) {
        return contenu.length >= signature.length
                && Arrays.equals(Arrays.copyOf(contenu, signature.length), signature);
    }

    private static boolean estDuTexte(byte[] contenu) {
        for (byte octet : contenu) {
            if (octet == 0) {
                return false;
            }
        }
        try {
            StandardCharsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(contenu));
            return true;
        } catch (CharacterCodingException illisible) {
            return false;
        }
    }
}
