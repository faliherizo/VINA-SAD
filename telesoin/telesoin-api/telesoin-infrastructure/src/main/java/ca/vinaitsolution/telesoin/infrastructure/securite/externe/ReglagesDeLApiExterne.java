package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import java.time.Duration;
import java.util.Optional;

/**
 * Réglages de l'API d'échange externe (ADR-0096), tous de configuration : le choix de l'émetteur n'est jamais une
 * condition du code.
 *
 * @param emetteur          adresse de l'émetteur de jetons ({@code iss}); vide, l'API externe refuse tout
 * @param adresseDesCles    adresse du jeu de clés publiques (JWKS); vide, découverte à partir de l'émetteur
 * @param audience          audience exigée dans chaque jeton ({@code aud})
 * @param dureeMaximale     durée de vie maximale admise d'un jeton ({@code exp - iat})
 * @param enTeteDuCertificat en-tête où le relais TLS transmet le certificat client (PEM encodé pour l'URL); vide, seul
 *                           le certificat de la connexion TLS terminée par le serveur lui-même est lu
 */
public record ReglagesDeLApiExterne(String emetteur, String adresseDesCles, String audience, Duration dureeMaximale,
                                    String enTeteDuCertificat) {

    public ReglagesDeLApiExterne {
        emetteur = nettoye(emetteur);
        adresseDesCles = nettoye(adresseDesCles);
        audience = nettoye(audience);
        enTeteDuCertificat = nettoye(enTeteDuCertificat);
        dureeMaximale = dureeMaximale == null ? Duration.ofMinutes(15) : dureeMaximale;
    }

    /** Vrai si un émetteur et une audience sont configurés : sans l'un ou l'autre, aucun jeton n'est admis. */
    public boolean configuree() {
        return !emetteur.isEmpty() && !audience.isEmpty();
    }

    public Optional<String> adresseDesClesExplicite() {
        return adresseDesCles.isEmpty() ? Optional.empty() : Optional.of(adresseDesCles);
    }

    public Optional<String> enTeteDuCertificatExplicite() {
        return enTeteDuCertificat.isEmpty() ? Optional.empty() : Optional.of(enTeteDuCertificat);
    }

    private static String nettoye(String valeur) {
        return valeur == null ? "" : valeur.strip();
    }
}
