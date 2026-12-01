package ca.vinaitsolution.telesoin.domain.usager;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.Optional;

/**
 * L'encodage d'un fichier exporté du RSIPA (ADR-0177). Il se déclare au format, il ne se devine pas : un octet qui
 * n'est pas de cet encodage fait refuser le fichier plutôt que de remplacer une lettre par une autre.
 */
public enum EncodageRsipa {
    UTF_8("UTF-8"),
    WINDOWS_1252("windows-1252"),
    ISO_8859_1("ISO-8859-1");

    private static final String MARQUE_D_ORDRE = "﻿";
    private final String nom;

    EncodageRsipa(String nom) {
        this.nom = nom;
    }

    /** Le texte du fichier, sans marque d'ordre; vide si des octets ne sont pas de cet encodage. */
    Optional<String> decoder(byte[] octets) {
        try {
            String texte = Charset.forName(nom).newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT).decode(ByteBuffer.wrap(octets)).toString();
            return Optional.of(texte.startsWith(MARQUE_D_ORDRE) ? texte.substring(1) : texte);
        } catch (CharacterCodingException illisible) {
            return Optional.empty();
        }
    }
}
