package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.CoffreDeSecrets;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.IdentiteAttestee;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

/**
 * OpenID Connect, flux du code d'autorisation avec PKCE (RFC 6749, RFC 7636, OpenID Connect Core
 * 1.0; devis 18.12; ADR-0025).
 *
 * <p>Standard, sans dépendre d'un produit : la découverte donne les points du fournisseur, le
 * jeton d'identité est validé entièrement ({@link ValidationDuJetonDIdentite}). Éprouvé contre un
 * fournisseur simulé qui émet de vrais jetons RS256 et publie ses clefs (essais d'infrastructure et
 * de bout en bout du serveur); compatible avec Entra ID et Keycloak, dont c'est le flux nominal.
 *
 * <p><strong>Minimisation (18.2).</strong> Seules les portées de la configuration sont demandées —
 * {@code openid} par défaut —, et seule la revendication de l'identifiant est lue. Les rôles, le
 * groupe et l'établissement ne viennent jamais du jeton.
 *
 * <p><strong>Ce qu'il ne fait pas.</strong> Ni SAML 2.0, ni provisionnement SCIM, ni déconnexion
 * par canal arrière : voir ADR-0025.
 *
 * <p><strong>Authentification du client (ADR-0249).</strong> Par secret partagé ({@code client_secret_post}), ou par
 * certificat ({@code private_key_jwt}, RFC 7523) : une assertion signée de la clef privée gardée au coffre, que
 * Microsoft recommande en production. Le choix est une donnée de la configuration de l'établissement.
 */
public class FederationOidc implements ProtocoleDeFederation {

    private final RestClient client;
    private final ObjectMapper lecteur;
    private final MetadonneesOidc metadonnees;
    private final ValidationDuJetonDIdentite validation;
    private final CoffreDeSecrets coffre;
    private final AssertionDuClient assertion;
    private final String adresseDeRetour;

    /** Les collaborateurs du protocole, réunis pour garder la signature lisible. */
    public record Collaborateurs(RestClient client, ObjectMapper lecteur, MetadonneesOidc metadonnees,
                                 ValidationDuJetonDIdentite validation, CoffreDeSecrets coffre,
                                 AssertionDuClient assertion) {
    }

    /**
     * @param adresseDeRetour l'adresse de retour de la plateforme, déclarée à l'identique chez chaque
     *                        fournisseur
     */
    public FederationOidc(Collaborateurs collaborateurs, String adresseDeRetour) {
        this.client = collaborateurs.client();
        this.lecteur = collaborateurs.lecteur();
        this.metadonnees = collaborateurs.metadonnees();
        this.validation = collaborateurs.validation();
        this.coffre = collaborateurs.coffre();
        this.assertion = collaborateurs.assertion();
        this.adresseDeRetour = adresseDeRetour;
    }

    @Override
    public String adresseDAutorisation(ConfigurationDeFederation configuration, DemandeDeFederation demande) {
        MetadonneesOidc.Points points = metadonnees.points(configuration.emetteur());
        Map<String, String> parametres = new LinkedHashMap<>();
        parametres.put("response_type", "code");
        parametres.put("client_id", configuration.identifiantClient());
        parametres.put("redirect_uri", adresseDeRetour);
        parametres.put("scope", configuration.porteesDemandees());
        parametres.put("state", demande.etat());
        parametres.put("nonce", demande.nonce());
        parametres.put("code_challenge", defi(demande.verificateur()));
        parametres.put("code_challenge_method", "S256");
        if (demande.invite() == DemandeDeFederation.Invite.REAUTHENTIFICATION) {
            // Preuve fraîche exigée : le fournisseur ne doit pas se contenter de sa propre session.
            parametres.put("prompt", "login");
            parametres.put("max_age", "0");
        }
        String requete = parametres.entrySet().stream()
                .map(parametre -> parametre.getKey() + "=" + encoder(parametre.getValue()))
                .collect(Collectors.joining("&"));
        String separateur = points.autorisation().getQuery() == null ? "?" : "&";
        return points.autorisation() + separateur + requete;
    }

    @Override
    public IdentiteAttestee attester(ConfigurationDeFederation configuration, DemandeDeFederation demande,
                                     String code) {
        MetadonneesOidc.Points points = metadonnees.points(configuration.emetteur());
        String secret = coffre.reveler(configuration.secret())
                .orElseThrow(() -> new AttestationRefusee(Motif.SECRET_INDISPONIBLE));
        MultiValueMap<String, String> formulaire = new LinkedMultiValueMap<>();
        formulaire.add("grant_type", "authorization_code");
        formulaire.add("code", code);
        formulaire.add("redirect_uri", adresseDeRetour);
        formulaire.add("client_id", configuration.identifiantClient());
        if (configuration.parCertificat()) {
            formulaire.add("client_assertion_type", AssertionDuClient.TYPE);
            formulaire.add("client_assertion", assertion.signer(CertificatDuClient.lire(secret),
                    configuration.identifiantClient(), points.jeton()));
        } else {
            formulaire.add("client_secret", secret);
        }
        // Le vérificateur n'a jamais quitté le serveur : un code intercepté ne s'échange pas sans lui.
        formulaire.add("code_verifier", demande.verificateur());
        String jeton = jetonDIdentite(echanger(points, formulaire));
        return validation.valider(jeton, configuration, demande, points);
    }

    private String echanger(MetadonneesOidc.Points points, MultiValueMap<String, String> formulaire) {
        try {
            return client.post().uri(points.jeton()).contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulaire).retrieve().body(String.class);
        } catch (RestClientResponseException refuse) {
            throw new AttestationRefusee(Motif.ECHANGE_REFUSE);
        } catch (RestClientException injoignable) {
            throw new AttestationRefusee(Motif.FOURNISSEUR_INJOIGNABLE);
        }
    }

    private String jetonDIdentite(String reponse) {
        try {
            JsonNode jetons = lecteur.readTree(reponse == null ? "" : reponse);
            String jeton = jetons.path("id_token").asText(null);
            if (jeton == null || jeton.isBlank()) {
                throw new AttestationRefusee(Motif.JETON_ABSENT);
            }
            return jeton;
        } catch (com.fasterxml.jackson.core.JsonProcessingException illisible) {
            throw new AttestationRefusee(Motif.JETON_ABSENT);
        }
    }

    /** Défi PKCE S256 : BASE64URL(SHA-256(vérificateur)), sans remplissage (RFC 7636 § 4.2). */
    static String defi(String verificateur) {
        return empreinte(verificateur, "SHA-256");
    }

    /**
     * L'algorithme est un paramètre pour que le refus d'un algorithme absent s'éprouve : SHA-256
     * est exigé de toute JVM, mais une JVM durcie (FIPS) pourrait en restreindre la liste, et l'on
     * veut alors une erreur nette au départ de la connexion plutôt qu'un défi vide.
     */
    static String empreinte(String verificateur, String algorithme) {
        try {
            byte[] empreinte = MessageDigest.getInstance(algorithme)
                    .digest(verificateur.getBytes(StandardCharsets.US_ASCII));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(empreinte);
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException("Algorithme d'empreinte indisponible : " + algorithme, absent);
        }
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }
}
