package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import java.net.URI;
import java.security.GeneralSecurityException;
import java.security.KeyFactory;
import java.security.interfaces.RSAPrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Base64;
import java.util.Objects;
import java.util.Optional;

/**
 * L'identité de Télésoin auprès de VinaSign (VS-ADR-004, ADR-0093) : application cliente enregistrée par l'exploitation
 * de VinaSign, authentifiée par une assertion signée de sa clé privée (OAuth 2.0 client credentials,
 * {@code private_key_jwt}). Aucun secret partagé.
 *
 * @param serveur l'adresse de l'API de VinaSign
 * @param emetteur l'émetteur des jetons de VinaSign, audience de l'assertion
 * @param kid l'identifiant de la clé dans le JWKS enregistré, s'il en déclare plusieurs
 */
public record AccesVinaSign(URI serveur, String emetteur, String clientId, RSAPrivateKey cle, Optional<String> kid) {

    /** La portée qu'exige la signature d'une empreinte. */
    public static final String PORTEE = "empreintes-signer";

    public AccesVinaSign {
        Objects.requireNonNull(serveur, "serveur");
        Objects.requireNonNull(cle, "cle");
        if (emetteur == null || emetteur.isBlank() || clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("VinaSign exige son émetteur et l'identifiant de l'application cliente.");
        }
        kid = Objects.requireNonNullElse(kid, Optional.<String>empty()).filter(valeur -> !valeur.isBlank());
    }

    /** La clé privée RSA d'une PEM PKCS#8 (« BEGIN PRIVATE KEY »), telle que le coffre la remet. */
    public static RSAPrivateKey clePrivee(String pem) {
        String corps = pem.replaceAll("-----(BEGIN|END) PRIVATE KEY-----", "").replaceAll("\\s", "");
        try {
            return (RSAPrivateKey) KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(corps)));
        } catch (IllegalArgumentException | GeneralSecurityException illisible) {
            // RSA est exigé de toute plateforme Java : seule une clé illisible mène ici.
            throw new IllegalArgumentException("La clé privée VinaSign n'est pas une clé RSA PKCS#8 en PEM.", illisible);
        }
    }
}
