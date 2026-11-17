package ca.vinaitsolution.telesoin.infrastructure.journal;

import ca.vinaitsolution.telesoin.domain.journal.Empreinte;
import ca.vinaitsolution.telesoin.domain.journal.FonctionDEmpreinte;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * SHA-256 de la forme canonique, en UTF-8 (ADR-0013).
 *
 * <p>Un algorithme public et sans clé, à dessein : l'organisme doit pouvoir refaire le calcul avec
 * ses propres outils. Ce qui protège d'une réécriture complète de la chaîne n'est pas un secret,
 * c'est l'empreinte de tête conservée hors de la plateforme.
 */
@Component
public class EmpreinteSha256 implements FonctionDEmpreinte {

    private final String algorithme;

    @Autowired
    public EmpreinteSha256() {
        this("SHA-256");
    }

    /*
     * L'algorithme est un paramètre pour une seule raison, comme dans Pseudonyme : le rattrapage
     * ci-dessous est imposé par MessageDigest, et le rendre atteignable par un essai vaut mieux
     * qu'un chemin dont personne ne sait s'il fait ce que son message annonce.
     */
    EmpreinteSha256(String algorithme) {
        this.algorithme = algorithme;
    }

    @Override
    public Empreinte calculer(String formeCanonique) {
        try {
            return new Empreinte(HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(formeCanonique.getBytes(StandardCharsets.UTF_8))));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible."
                    .formatted(algorithme), absent);
        }
    }
}
