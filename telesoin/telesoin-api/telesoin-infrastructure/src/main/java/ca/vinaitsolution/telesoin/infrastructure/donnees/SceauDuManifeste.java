package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.SerializationFeature;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Le sceau du manifeste, tel qu'il entre dans l'archive (ADR-0113) : {@code manifeste.sceau.json} le décrit et dit
 * comment le vérifier hors ligne; {@code manifeste.p7s} porte la signature CMS détachée (DER) quand le fournisseur en
 * produit une. Ni l'un ni l'autre n'est au manifeste : ils le scellent.
 */
public final class SceauDuManifeste {

    public static final String DESCRIPTION = "manifeste.sceau.json";
    public static final String SIGNATURE = "manifeste.p7s";
    static final String FORMAT = "telesoin-sceau-du-manifeste/1";
    static final String VERIFICATION_CMS = "1) openssl cms -verify -binary -inform DER -in manifeste.p7s -content "
            + "manifeste.json -CAfile <chaîne du fournisseur> -out /dev/null; 2) pour chaque fichier du manifeste, "
            + "comparer sha256sum à son empreinte.";
    static final String VERIFICATION_INTERNE = "Sceau interne (aucun jeton cryptographique) : comparer sha256sum "
            + "manifeste.json à l'empreinte ci-dessus, puis chaque fichier à son empreinte au manifeste; l'empreinte "
            + "est aussi consignée à la preuve du paquet.";
    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().enable(SerializationFeature.INDENT_OUTPUT).build();

    private SceauDuManifeste() {
    }

    /** Les fichiers du sceau, par nom; aucun si l'archive n'est pas scellée. */
    public static Map<String, byte[]> fichiers(Optional<SceauElectronique> scelle) {
        Map<String, byte[]> fichiers = new LinkedHashMap<>();
        if (scelle.isEmpty()) {
            return fichiers;
        }
        SceauElectronique sceau = scelle.get();
        Map<String, Object> description = new LinkedHashMap<>();
        description.put("format", FORMAT);
        description.put("fichierScelle", "manifeste.json");
        description.put("algorithme", "SHA-256");
        description.put("empreinte", sceau.empreinte().hex());
        description.put("fournisseur", sceau.fournisseur());
        description.put("scelleLe", sceau.scelleLe().toString());
        description.put("horodate", sceau.horodate());
        description.put("signature", sceau.signature().map(cms -> SIGNATURE).orElse(null));
        description.put("verification", sceau.signature().isPresent() ? VERIFICATION_CMS : VERIFICATION_INTERNE);
        fichiers.put(DESCRIPTION, json(description));
        sceau.signature().ifPresent(cms -> fichiers.put(SIGNATURE, Base64.getDecoder().decode(cms)));
        return fichiers;
    }

    /* Visible des essais, comme DescriptionDuPaquet.json : le rattrapage imposé par Jackson y devient atteignable. */
    static byte[] json(Object description) {
        try {
            return JSON.writeValueAsBytes(description);
        } catch (JacksonException impossible) {
            throw new IllegalStateException("Description du sceau impossible à écrire.", impossible);
        }
    }
}
