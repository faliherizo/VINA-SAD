package ca.vinaitsolution.telesoin.domain.exercice;

import java.util.Optional;

/**
 * Le motif retenu pour une correction, tel que la règle de son type d'information l'a admis
 * (Devis 4.7).
 *
 * <p>Il ne se construit que par {@link RegleDeConsignation#motif(String)} : une correction ne peut donc
 * pas recevoir un motif que la règle n'a pas vérifié — exigé et absent, ou trop long. La signature des
 * corrections rend l'oubli de la règle inexprimable.
 */
public final class MotifDeCorrection {

    private static final MotifDeCorrection AUCUN = new MotifDeCorrection(null);

    private final String texte;

    private MotifDeCorrection(String texte) {
        this.texte = texte;
    }

    static MotifDeCorrection de(String texte) {
        return texte == null ? AUCUN : new MotifDeCorrection(texte);
    }

    /** Le motif, ou rien si la règle le rendait facultatif et qu'aucun n'a été saisi. */
    public Optional<String> texte() {
        return Optional.ofNullable(texte);
    }
}
