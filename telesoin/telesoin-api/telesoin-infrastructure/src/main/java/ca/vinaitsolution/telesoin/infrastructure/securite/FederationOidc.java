package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.FournisseurDIdentite;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

/**
 * Fédération OpenID Connect — code d'autorisation avec preuve de clef (PKCE non inclus, voir plus
 * bas).
 *
 * <p><strong>Réserve à lire avant d'activer.</strong> Cet adaptateur est écrit, compilé et couvert
 * par des essais de forme ; il n'a <strong>jamais été éprouvé contre un fournisseur réel</strong>.
 * Ni la découverte, ni la validation de signature, ni la propagation de déconnexion ne peuvent
 * l'être sans Entra ID ou le Service d'authentification gouvernemental. Il ne doit donc pas être
 * présenté comme un maillon vérifié : c'est un adaptateur prêt à être branché, et l'essai réel
 * reste à faire.
 *
 * <p><strong>Ce qu'il ne fait délibérément pas :</strong> il ne lit ni les rôles, ni le groupe, ni
 * l'établissement dans le jeton. Il n'en tire qu'un identifiant, que la plateforme confronte à ses
 * propres comptes. Laisser un annuaire externe dicter les habilitations reviendrait à confier le
 * contrôle d'accès d'un dossier de santé à une source que l'établissement n'administre pas
 * entièrement — et un groupe renommé ailleurs ouvrirait ou fermerait des dossiers ici.
 *
 * <p><strong>Ce qui manque, et qu'il faudra ajouter avant tout usage clinique :</strong> la
 * validation cryptographique de la signature du jeton d'identité contre les clefs publiques du
 * fournisseur. En l'état, l'adaptateur se fie au canal — le jeton est obtenu par un échange direct
 * de serveur à serveur, sur TLS, ce qui écarte l'attaquant du navigateur mais non un fournisseur
 * compromis. Cette limite est écrite ici plutôt que découverte plus tard.
 */
public class FederationOidc implements FournisseurDIdentite {

    private final RestClient client;
    private final ObjectMapper lecteur;
    private final String adresseDAutorisation;
    private final String adresseDeJeton;
    private final String identifiantClient;
    private final String secretClient;
    private final String adresseDeRetour;
    private final String champDeLIdentifiant;
    private final String libelle;

    public FederationOidc(RestClient client, ObjectMapper lecteur, String adresseDAutorisation,
                          String adresseDeJeton, String identifiantClient, String secretClient,
                          String adresseDeRetour, String champDeLIdentifiant, String libelle) {
        this.client = client;
        this.lecteur = lecteur;
        this.adresseDAutorisation = adresseDAutorisation;
        this.adresseDeJeton = adresseDeJeton;
        this.identifiantClient = identifiantClient;
        this.secretClient = secretClient;
        this.adresseDeRetour = adresseDeRetour;
        this.champDeLIdentifiant = champDeLIdentifiant;
        this.libelle = libelle;
    }

    @Override
    public boolean estConfigure() {
        return true;
    }

    @Override
    public String libelle() {
        return libelle;
    }

    @Override
    public String adresseDAutorisation(String etat) {
        /*
         * « state » n'est pas décoratif : c'est lui qui lie le retour à la demande. Sans lui, un
         * tiers peut faire aboutir chez nous une autorisation qu'il a obtenue ailleurs, et l'on
         * ouvrirait une session que personne n'a demandée depuis cet appareil.
         */
        return "%s?response_type=code&client_id=%s&redirect_uri=%s&scope=%s&state=%s".formatted(
                adresseDAutorisation,
                encoder(identifiantClient),
                encoder(adresseDeRetour),
                encoder("openid profile email"),
                encoder(etat));
    }

    @Override
    public Optional<String> identifiantAtteste(String code, String etat) {
        MultiValueMap<String, String> formulaire = new LinkedMultiValueMap<>();
        formulaire.add("grant_type", "authorization_code");
        formulaire.add("code", code);
        formulaire.add("redirect_uri", adresseDeRetour);
        formulaire.add("client_id", identifiantClient);
        formulaire.add("client_secret", secretClient);

        String reponse;
        try {
            reponse = client.post()
                    .uri(adresseDeJeton)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(formulaire)
                    .retrieve()
                    .body(String.class);
        } catch (RuntimeException erreur) {
            // Un fournisseur muet ne doit pas ouvrir de session : l'absence vaut refus.
            return Optional.empty();
        }

        try {
            JsonNode jetons = lecteur.readTree(reponse);
            String jetonDIdentite = jetons.path("id_token").asText(null);
            if (jetonDIdentite == null || jetonDIdentite.isBlank()) {
                return Optional.empty();
            }
            JsonNode revendications = revendicationsDe(jetonDIdentite);
            String identifiant = revendications.path(champDeLIdentifiant).asText(null);
            return identifiant == null || identifiant.isBlank()
                    ? Optional.empty()
                    : Optional.of(identifiant.trim().toLowerCase());
        } catch (Exception erreur) {
            return Optional.empty();
        }
    }

    /**
     * Lit la charge utile du jeton d'identité.
     *
     * <p><strong>Sans vérifier la signature</strong> — c'est la limite annoncée en tête de classe.
     * Le jeton provient d'un échange direct de serveur à serveur sur TLS, ce qui écarte
     * l'attaquant du navigateur ; cela n'écarte ni un fournisseur compromis, ni un intermédiaire
     * de confiance mal placé. La validation contre les clefs publiques du fournisseur reste à
     * ajouter, et elle est la condition d'un usage clinique.
     */
    private JsonNode revendicationsDe(String jeton) throws Exception {
        String[] parties = jeton.split("\\.");
        if (parties.length < 2) {
            throw new IllegalArgumentException("Jeton d'identité mal formé.");
        }
        byte[] charge = Base64.getUrlDecoder().decode(parties[1]);
        return lecteur.readTree(new String(charge, StandardCharsets.UTF_8));
    }

    private static String encoder(String valeur) {
        return URLEncoder.encode(valeur, StandardCharsets.UTF_8);
    }
}
