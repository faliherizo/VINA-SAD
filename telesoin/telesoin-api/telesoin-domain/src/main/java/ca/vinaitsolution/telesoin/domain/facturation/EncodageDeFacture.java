package ca.vinaitsolution.telesoin.domain.facturation;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.util.Optional;

/** L'encodage d'un fichier de facture (critère 9.1, ADR-0110); ce qui n'en est pas est refusé, jamais remplacé. */
public enum EncodageDeFacture {
    UTF_8("UTF-8"),
    WINDOWS_1252("windows-1252"),
    ISO_8859_1("ISO-8859-1");

    private static final String MARQUE_D_ORDRE = "﻿";
    private final String nom;

    EncodageDeFacture(String nom) {
        this.nom = nom;
    }

    public String nom() {
        return nom;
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
