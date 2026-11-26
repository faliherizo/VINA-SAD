package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Le sceau apposé sur l'empreinte d'un récapitulatif signé par l'usager (ADR-0103), tel que le fournisseur de
 * signature électronique de l'établissement l'a rendu (ADR-0093) : qui l'a apposé, l'empreinte SHA-256 scellée, la
 * signature CMS en base64 s'il en produit une, et si elle est horodatée par une autorité tierce. Le suivi des services
 * rendus le tient pour une donnée : il ne dépend pas du module des signatures, qu'un adaptateur traduit.
 *
 * @param empreinte SHA-256 hexadécimal en minuscules, seule donnée transmise au fournisseur
 */
public record SceauDeLaPreuve(String fournisseur, String empreinte, Optional<String> signature, boolean horodate,
                              Instant scelleLe) {

    private static final Pattern HEXADECIMAL = Pattern.compile("[0-9a-f]{64}");
    private static final String ALGORITHME = "SHA-256";

    public SceauDeLaPreuve {
        if (fournisseur == null || fournisseur.isBlank() || empreinte == null
                || !HEXADECIMAL.matcher(empreinte).matches() || scelleLe == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.sceau-nomme-son-fournisseur-empreinte-sha-256",
                    "Un sceau nomme son fournisseur, l'empreinte SHA-256 scellée et l'instant.");
        }
        signature = Objects.requireNonNullElse(signature, Optional.<String>empty());
        if (horodate && signature.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.sceau-horodate-porte-sa-signature-jeton",
                    "Un sceau horodaté porte sa signature : le jeton d'horodatage y est inclus.");
        }
    }

    /** L'empreinte SHA-256 hexadécimale de ce texte, encodé en UTF-8. */
    public static String empreinteDe(String texte) {
        return condenser(ALGORITHME, texte);
    }

    /**
     * Condensat par l'algorithme nommé : un paramètre pour que le rattrapage qu'impose {@code MessageDigest} soit
     * éprouvé par un essai plutôt que laissé sans preuve (comme {@code EmpreinteDuContenu}).
     */
    static String condenser(String algorithme, String texte) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme)
                    .digest(texte.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("L'algorithme « %s » devrait être disponible.".formatted(algorithme), absent);
        }
    }

    /** Vrai si ce sceau porte sur ce texte. */
    public boolean porteSur(String texte) {
        return empreinte.equals(empreinteDe(texte));
    }
}
