package ca.vinaitsolution.telesoin.application.doubles;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Le fichier d'essai normalisé EICAR, reconnu comme une menace par tout antivirus sans en être une. Il est
 * <strong>construit à l'exécution</strong> à partir de fragments inversés : la chaîne n'apparaît en clair ni dans le
 * dépôt ni dans les classes compilées, pour ne pas déclencher l'antivirus des postes et de l'intégration continue.
 */
public final class FichierDEssaiEicar {

    private static final List<String> FRAGMENTS_INVERSES = List.of(
            "$}7)CC7)^P(45XZP\\4[PA@%P!O5X", "-SURIVITNA-DRADNATS-RACIE", "*H+H$!ELIF-TSET");

    private FichierDEssaiEicar() {
    }

    /** Les 68 octets du fichier d'essai, en ASCII. */
    public static byte[] contenu() {
        StringBuilder chaine = new StringBuilder();
        FRAGMENTS_INVERSES.forEach(fragment -> chaine.append(new StringBuilder(fragment).reverse()));
        return chaine.toString().getBytes(StandardCharsets.US_ASCII);
    }
}
