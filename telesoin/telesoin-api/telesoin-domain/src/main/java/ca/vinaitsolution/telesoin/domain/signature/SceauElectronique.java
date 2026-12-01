package ca.vinaitsolution.telesoin.domain.signature;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Le sceau électronique apposé sur l'empreinte d'un document à chaque acte accordé (critère 4.8, ADR-0093).
 *
 * <p>Il nomme le fournisseur qui l'a apposé — c'est lui, et lui seul, qui sait le vérifier —, l'empreinte scellée, la
 * signature rendue (CMS détaché encodé en base64) quand le fournisseur en produit une, et si elle porte un jeton
 * d'horodatage RFC 3161. Le sceau ne contient aucun renseignement de santé : seulement l'empreinte (mode « empreinte »).
 *
 * @param signature absente pour la signature authentifiée interne, qui ne produit pas de jeton cryptographique
 * @param horodate vrai si la signature porte un jeton d'horodatage d'une autorité tierce
 */
public record SceauElectronique(String fournisseur, EmpreinteDuContenu empreinte, Optional<String> signature,
                                boolean horodate, Instant scelleLe) {

    /** La borne de VinaSign pour une signature CMS détachée, encodée en base64. */
    public static final int LONGUEUR_MAXIMALE_DE_LA_SIGNATURE = 200_000;

    private static final Pattern FOURNISSEUR = Pattern.compile("[a-z][a-z0-9-]{1,39}");
    private static final Pattern BASE64 = Pattern.compile("[A-Za-z0-9+/]+={0,2}");

    public SceauElectronique {
        if (fournisseur == null || !FOURNISSEUR.matcher(fournisseur).matches()) {
            throw new RegleMetierViolee("refus.domaine.signature.fournisseur-signature-invalide",
                    "Fournisseur de signature invalide : « {{fournisseur}} ».",
                    ParametreDeRefus.texte("fournisseur", String.valueOf(fournisseur)));
        }
        Objects.requireNonNull(empreinte, "empreinte");
        Objects.requireNonNull(scelleLe, "scelleLe");
        signature = Objects.requireNonNullElse(signature, Optional.<String>empty());
        if (signature.isPresent() && !estUneSignature(signature.get())) {
            throw new RegleMetierViolee("refus.domaine.signature.signature-electronique-cms-encode-base64-plus-caracteres",
                    "Une signature électronique est un CMS encodé en base64, d'au plus {{longueurMaximaleDeLaSignature}} caractères.",
                    ParametreDeRefus.texte("longueurMaximaleDeLaSignature", String.valueOf(LONGUEUR_MAXIMALE_DE_LA_SIGNATURE)));
        }
        if (horodate && signature.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.signature.sceau-horodate-porte-signature-jeton-horodatage-inclus",
                    "Un sceau horodaté porte sa signature : le jeton d'horodatage y est inclus.");
        }
    }

    private static boolean estUneSignature(String valeur) {
        return valeur.length() <= LONGUEUR_MAXIMALE_DE_LA_SIGNATURE && BASE64.matcher(valeur).matches();
    }

    /** Vrai si ce sceau a été apposé par ce fournisseur. */
    public boolean estDe(String code) {
        return fournisseur.equals(code);
    }
}
