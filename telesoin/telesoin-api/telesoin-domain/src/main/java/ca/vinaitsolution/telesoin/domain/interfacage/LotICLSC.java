package ca.vinaitsolution.telesoin.domain.interfacage;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Un lot de transmission à I-CLSC (critère 2.6, ADR-0064), au format TSI1 — format d'hypothèse, versionné, en attendant
 * les spécifications du cadre normatif I-CLSC (QR-24) : un en-tête (format, établissement, numéro, instant, nombre),
 * une ligne par fait, une fin qui répète le nombre et porte l'empreinte SHA-256 des lignes de faits. Le destinataire
 * vérifie l'intégrité; un lot redéposé sous le même numéro remplace le précédent, à l'identique.
 */
public record LotICLSC(String numero, IdentifiantEtablissement etablissement, Instant genereLe, List<FaitICLSC> faits) {

    public static final String FORMAT = "TSI1";
    public static final int TAILLE_MAXIMALE = 5000;
    private static final Pattern NUMERO = Pattern.compile("[A-Z0-9-]{1,64}");

    public LotICLSC {
        if (numero == null || !NUMERO.matcher(numero).matches()) {
            throw new RegleMetierViolee("Le numéro d'un lot I-CLSC s'écrit en majuscules, chiffres et tirets.");
        }
        if (etablissement == null || genereLe == null || faits == null || faits.isEmpty()) {
            throw new RegleMetierViolee("Un lot I-CLSC a un établissement, un instant et au moins un fait.");
        }
        if (faits.size() > TAILLE_MAXIMALE) {
            throw new RegleMetierViolee("Un lot I-CLSC tient au plus 5000 faits.");
        }
        faits = List.copyOf(faits);
    }

    /** Le nom du fichier déposé : le numéro, qui rend le dépôt idempotent. */
    public String nomDeFichier() {
        return numero + ".tsi";
    }

    /** Le contenu du lot, en UTF-8, une ligne par enregistrement. */
    public byte[] contenu() {
        StringBuilder lignes = new StringBuilder();
        faits.forEach(fait -> lignes.append(fait.ligne()).append('\n'));
        String corps = lignes.toString();
        String entete = String.join("|", "EN", FORMAT, etablissement.code(), numero, genereLe.toString(),
                String.valueOf(faits.size()));
        String fin = String.join("|", "FIN", String.valueOf(faits.size()), empreinte("SHA-256", corps));
        return (entete + "\n" + corps + fin + "\n").getBytes(StandardCharsets.UTF_8);
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé — un paramètre, comme dans {@code EmpreinteDuContenu}, pour que le
     * rattrapage qu'impose {@code MessageDigest.getInstance} soit atteint par un essai.
     */
    static String empreinte(String algorithme, String corps) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(corps.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absente) {
            throw new IllegalStateException("L'algorithme « " + algorithme + " » devrait être disponible.", absente);
        }
    }
}
