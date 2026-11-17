package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.CalculTotp;
import java.nio.ByteBuffer;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Code temporel à usage unique, selon la RFC 6238.
 *
 * <p>Écrit ici plutôt qu'emprunté à une bibliothèque, et c'est un choix mesuré : l'algorithme tient
 * en trente lignes, il ne changera plus — la RFC date de 2011 et les applications d'authentification
 * du marché s'y tiennent —, et une dépendance de plus est une dépendance de plus à auditer pour un
 * projet du réseau de la santé.
 *
 * <p>Trois paramètres sont figés parce que ce sont ceux qu'attendent les applications usuelles :
 * HMAC-SHA1, six chiffres, tranches de trente secondes. Les rendre configurables laisserait
 * produire un secret que le téléphone de la personne ne saurait pas lire, et l'erreur ne se
 * découvrirait qu'au moment de confirmer.
 */
public class CalculTotpHmac implements CalculTotp {

    private static final String ALGORITHME = "HmacSHA1";
    private static final int CHIFFRES = 6;
    private static final int[] PUISSANCES = {1, 10, 100, 1_000, 10_000, 100_000, 1_000_000};

    @Override
    public String codePour(String secret, long pas) {
        byte[] clef = Base32.decoder(secret);
        byte[] compteur = ByteBuffer.allocate(Long.BYTES).putLong(pas).array();

        byte[] empreinte;
        try {
            Mac mac = Mac.getInstance(ALGORITHME);
            mac.init(new SecretKeySpec(clef, ALGORITHME));
            empreinte = mac.doFinal(compteur);
        } catch (NoSuchAlgorithmException | InvalidKeyException erreur) {
            // HMAC-SHA1 fait partie de toute machine virtuelle Java : son absence n'est pas une
            // condition d'exécution à rattraper, c'est une plateforme inutilisable.
            throw new IllegalStateException("Calcul du code temporel impossible.", erreur);
        }

        /*
         * Troncature dynamique de la RFC : les quatre derniers bits désignent où lire.
         *
         * Le masque 0x7F sur le premier octet retire le bit de signe — sans lui, un entier négatif
         * produirait un code à sept chiffres une fois sur deux, et le défaut passerait inaperçu
         * pendant des jours puisqu'il ne survient qu'une fois sur deux.
         */
        int decalage = empreinte[empreinte.length - 1] & 0x0F;
        int binaire = ((empreinte[decalage] & 0x7F) << 24)
                | ((empreinte[decalage + 1] & 0xFF) << 16)
                | ((empreinte[decalage + 2] & 0xFF) << 8)
                | (empreinte[decalage + 3] & 0xFF);

        // Parenthèses indispensables : sans elles, « formatted » ne s'applique qu'au littéral
        // « d » et le code rendu vaut la chaîne « %06d ». La concaténation masque l'erreur, que
        // le compilateur accepte sans broncher.
        return ("%0" + CHIFFRES + "d").formatted(binaire % PUISSANCES[CHIFFRES]);
    }
}
