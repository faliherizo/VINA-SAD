package ca.vinaitsolution.telesoin.domain.partenaire;

import java.util.Arrays;
import java.util.Optional;

/**
 * La liste blanche des formats qu'un partenaire peut déposer (critère 8.4, ADR-0089), reconnus à leurs premiers octets
 * et non au type que le navigateur déclare. Les signatures sont celles des pièces du dossier (ADR-0061); elles sont
 * tenues ici parce que le module « partenaires » ne requiert pas le dossier de santé, et un format accepté se verse au
 * dossier sous le même nom.
 */
public enum FormatDePieceDeposee {
    PDF("application/pdf", new byte[] {'%', 'P', 'D', 'F', '-'}),
    JPEG("image/jpeg", new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF}),
    PNG("image/png", new byte[] {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});

    private final String typeDuContenu;
    private final byte[] signature;

    FormatDePieceDeposee(String typeDuContenu, byte[] signature) {
        this.typeDuContenu = typeDuContenu;
        this.signature = signature;
    }

    public String typeDuContenu() {
        return typeDuContenu;
    }

    /** Le format que révèlent les premiers octets du contenu; aucun s'il n'est pas dans la liste blanche. */
    public static Optional<FormatDePieceDeposee> reconnaitre(byte[] contenu) {
        return Arrays.stream(values()).filter(format -> contenu.length >= format.signature.length
                && Arrays.equals(contenu, 0, format.signature.length, format.signature, 0, format.signature.length))
                .findFirst();
    }
}
