package ca.vinaitsolution.telesoin.infrastructure.securite;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.UnaryOperator;

/**
 * Fournisseur OpenID Connect simulé, mais réel au sens du protocole (ADR-0025).
 *
 * <p>Un vrai serveur HTTP sur la boucle locale, qui publie sa découverte et ses clefs, émet de vrais
 * jetons d'identité signés RS256 et <strong>vérifie PKCE</strong> à l'échange du code comme le ferait
 * Entra ID ou Keycloak : un vérificateur absent ou faux est refusé. Ce n'est pas une doublure de
 * l'adaptateur : l'adaptateur le joint par HTTP et valide ses jetons avec ses clefs publiées.
 *
 * <p>Les essais l'altèrent pour éprouver chaque refus : signature d'une clef étrangère, émetteur ou
 * audience erronés, jeton expiré, nonce d'une autre demande, rotation des clefs.
 *
 * <p><strong>À la forme d'Entra ID v2.0 (ADR-0249)</strong>, s'il est construit avec un locataire : chemins
 * {@code /<tid>/v2.0}, {@code /<tid>/oauth2/v2.0/...}, {@code /<tid>/discovery/v2.0/keys}; jetons portant {@code ver},
 * {@code tid}, {@code oid} et {@code groups}; authentification du client par assertion signée
 * ({@code private_key_jwt}) vérifiée contre le certificat inscrit — signature, émetteur et sujet, audience, échéance,
 * empreinte, usage unique. Ce n'est pas Entra ID : seulement la forme publique de ses échanges.
 */
public final class FournisseurOidcSimule implements AutoCloseable {

    public static final String CLIENT = "telesoin";
    public static final String SECRET = "secret-du-client-d-essai";

    private final HttpServer serveur;
    private final String emetteur;
    private final Clock horloge;
    private final Map<String, Autorisation> codes = new ConcurrentHashMap<>();
    private final AtomicInteger lecturesDesClefs = new AtomicInteger();
    private final AtomicInteger echangesRefuses = new AtomicInteger();
    private volatile RSAKey clef;
    private volatile String identifiant = "inf.tremblay";
    private volatile List<String> methodes = List.of("pwd");
    private volatile UnaryOperator<JWTClaimsSet.Builder> alteration = UnaryOperator.identity();
    private volatile RSAKey clefDeSignature;
    private volatile Map<String, String> derniereAutorisation = Map.of();
    private final String locataire;
    private volatile String tidAtteste;
    private volatile List<String> groupes = List.of();
    private volatile java.security.cert.X509Certificate certificatDuClient;
    private final java.util.Set<String> assertionsVues = ConcurrentHashMap.newKeySet();
    private volatile Map<String, String> dernierEchange = Map.of();

    /** Ce que le fournisseur retient d'une autorisation, jusqu'à l'échange du code. */
    private record Autorisation(String client, String retour, String nonce, String defi) {
    }

    public FournisseurOidcSimule(Clock horloge) {
        this(horloge, null);
    }

    /**
     * @param locataire {@code null} pour un fournisseur à la Keycloak ({@code /realms/essai}); sinon le {@code tid}
     *                  d'un locataire à la forme d'Entra ID v2.0
     */
    public FournisseurOidcSimule(Clock horloge, String locataire) {
        this.horloge = horloge;
        this.locataire = locataire;
        this.tidAtteste = locataire;
        this.clef = nouvelleClef("clef-1");
        try {
            serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
        String racine = "http://127.0.0.1:" + serveur.getAddress().getPort();
        if (locataire == null) {
            emetteur = racine + "/realms/essai";
            serveur.createContext("/realms/essai/.well-known/openid-configuration", this::decouverte);
            serveur.createContext("/realms/essai/clefs", this::clefs);
            serveur.createContext("/realms/essai/autoriser", this::autoriser);
            serveur.createContext("/realms/essai/jeton", this::jeton);
        } else {
            emetteur = racine + "/" + locataire + "/v2.0";
            serveur.createContext("/" + locataire + "/v2.0/.well-known/openid-configuration", this::decouverte);
            serveur.createContext("/" + locataire + "/discovery/v2.0/keys", this::clefs);
            serveur.createContext("/" + locataire + "/oauth2/v2.0/authorize", this::autoriser);
            serveur.createContext("/" + locataire + "/oauth2/v2.0/token", this::jeton);
        }
        serveur.start();
    }

    /** Adresse d'échange du code, telle que la découverte la publie : l'audience attendue de l'assertion. */
    public String adresseDEchange() {
        return locataire == null ? emetteur + "/jeton"
                : emetteur.substring(0, emetteur.length() - "/v2.0".length()) + "/oauth2/v2.0/token";
    }

    /** Les groupes que les prochains jetons porteront ({@code groups}). */
    public FournisseurOidcSimule groupes(String... identifiants) {
        this.groupes = List.of(identifiants);
        return this;
    }

    /** Le {@code tid} que les prochains jetons attesteront, distinct au besoin du locataire de l'émetteur. */
    public FournisseurOidcSimule attesterLeLocataire(String tid) {
        this.tidAtteste = tid;
        return this;
    }

    /**
     * Inscrit le certificat du client : l'échange exigera désormais une assertion {@code private_key_jwt} signée de
     * sa clef, et refusera le secret partagé.
     */
    public FournisseurOidcSimule exigerLeCertificat(java.security.cert.X509Certificate certificat) {
        this.certificatDuClient = certificat;
        return this;
    }

    /** Les paramètres du dernier échange reçu (sans les valeurs secrètes). */
    public Map<String, String> dernierEchange() {
        return dernierEchange;
    }

    public String emetteur() {
        return emetteur;
    }

    /** La personne qui s'authentifie chez le fournisseur, et les méthodes qu'il attestera ({@code amr}). */
    public FournisseurOidcSimule connecter(String identifiant, String... methodes) {
        this.identifiant = identifiant;
        this.methodes = methodes.length == 0 ? List.of("pwd") : List.of(methodes);
        return this;
    }

    private volatile boolean desactivee;

    /** Revient au comportement nominal : ni altération, ni clef étrangère, ni identité désactivée. */
    public FournisseurOidcSimule reinitialiser() {
        alteration = UnaryOperator.identity();
        clefDeSignature = null;
        desactivee = false;
        methodes = List.of("pwd");
        return this;
    }

    /** Désactive dans l'annuaire l'identité connectée : le fournisseur refusera de l'authentifier. */
    public FournisseurOidcSimule desactiverLIdentite() {
        this.desactivee = true;
        return this;
    }

    /** Altère les revendications du prochain jeton émis : émetteur, audience, échéance, nonce… */
    public FournisseurOidcSimule alterer(UnaryOperator<JWTClaimsSet.Builder> alteration) {
        this.alteration = alteration;
        return this;
    }

    /** Signe les prochains jetons avec une clef que le fournisseur ne publie pas. */
    public FournisseurOidcSimule signerAvecUneClefEtrangere() {
        this.clefDeSignature = nouvelleClef(clef.getKeyID());
        return this;
    }

    /** Rotation : une nouvelle clef remplace l'ancienne, publiée et utilisée dès maintenant. */
    public FournisseurOidcSimule fairePivoterLaClef(String nouvelIdentifiant) {
        this.clef = nouvelleClef(nouvelIdentifiant);
        return this;
    }

    public int lecturesDesClefs() {
        return lecturesDesClefs.get();
    }

    public int echangesRefuses() {
        return echangesRefuses.get();
    }

    /** Les paramètres de la dernière demande d'autorisation reçue (portées, défi PKCE, invite…). */
    public Map<String, String> derniereAutorisation() {
        return derniereAutorisation;
    }

    /**
     * Joue le rôle du navigateur et de la personne : suit l'adresse d'autorisation, s'authentifie,
     * et rend l'adresse de retour que le fournisseur redirigerait vers la plateforme.
     */
    public URI suivre(String adresseDAutorisation) {
        try {
            var connexion = (java.net.HttpURLConnection) URI.create(adresseDAutorisation).toURL().openConnection();
            connexion.setInstanceFollowRedirects(false);
            String destination = connexion.getHeaderField("Location");
            connexion.disconnect();
            return URI.create(destination);
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }

    /** Un jeton signé par ce fournisseur, hors de tout échange — pour éprouver la validation seule. */
    public String jetonPour(String nonce) {
        return signer(revendications(nonce));
    }

    private volatile boolean arrete;

    @Override
    public void close() {
        if (!arrete) {
            arrete = true;
            serveur.stop(0);
        }
    }

    private void decouverte(HttpExchange echange) throws IOException {
        if (locataire != null) {
            String racine = emetteur.substring(0, emetteur.length() - "/v2.0".length());
            repondre(echange, 200, """
                    {"issuer":"%1$s","authorization_endpoint":"%2$s/oauth2/v2.0/authorize",\
                    "token_endpoint":"%2$s/oauth2/v2.0/token","jwks_uri":"%2$s/discovery/v2.0/keys",\
                    "response_types_supported":["code"],"code_challenge_methods_supported":["S256"],\
                    "token_endpoint_auth_methods_supported":["client_secret_post","private_key_jwt"],\
                    "id_token_signing_alg_values_supported":["RS256"]}""".formatted(emetteur, racine));
            return;
        }
        repondre(echange, 200, """
                {"issuer":"%1$s","authorization_endpoint":"%1$s/autoriser","token_endpoint":"%1$s/jeton",\
                "jwks_uri":"%1$s/clefs","response_types_supported":["code"],\
                "code_challenge_methods_supported":["S256"],"id_token_signing_alg_values_supported":["RS256"]}"""
                .formatted(emetteur));
    }

    private void clefs(HttpExchange echange) throws IOException {
        lecturesDesClefs.incrementAndGet();
        repondre(echange, 200, new JWKSet(clef.toPublicJWK()).toString());
    }

    private void autoriser(HttpExchange echange) throws IOException {
        Map<String, String> parametres = decoder(echange.getRequestURI().getRawQuery());
        derniereAutorisation = Map.copyOf(parametres);
        if (desactivee) {
            // L'identité a été désactivée dans l'annuaire : le fournisseur refuse de l'authentifier.
            echange.getResponseHeaders().add("Location", parametres.get("redirect_uri")
                    + "?error=access_denied&state=" + URLEncoder.encode(parametres.getOrDefault("state", ""),
                    StandardCharsets.UTF_8));
            echange.sendResponseHeaders(302, -1);
            echange.close();
            return;
        }
        String code = UUID.randomUUID().toString();
        codes.put(code, new Autorisation(parametres.get("client_id"), parametres.get("redirect_uri"),
                parametres.get("nonce"), parametres.get("code_challenge")));
        String retour = parametres.get("redirect_uri") + "?code=" + code + "&state="
                + URLEncoder.encode(parametres.getOrDefault("state", ""), StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Location", retour);
        echange.sendResponseHeaders(302, -1);
        echange.close();
    }

    /** L'échange du code : client, adresse de retour, usage unique et PKCE vérifiés. */
    private void jeton(HttpExchange echange) throws IOException {
        Map<String, String> formulaire = decoder(new String(echange.getRequestBody().readAllBytes(),
                StandardCharsets.UTF_8));
        Map<String, String> vu = new TreeMap<>(formulaire);
        vu.remove("client_secret");
        dernierEchange = Map.copyOf(vu);
        Autorisation autorisation = codes.remove(formulaire.getOrDefault("code", ""));
        boolean recevable = autorisation != null
                && "authorization_code".equals(formulaire.get("grant_type"))
                && CLIENT.equals(formulaire.get("client_id")) && clientAuthentifie(formulaire)
                && autorisation.retour().equals(formulaire.get("redirect_uri"))
                && formulaire.get("code_verifier") != null
                && defi(formulaire.get("code_verifier")).equals(autorisation.defi());
        if (!recevable) {
            echangesRefuses.incrementAndGet();
            repondre(echange, 400, "{\"error\":\"invalid_grant\"}");
            return;
        }
        repondre(echange, 200, "{\"access_token\":\"opaque\",\"token_type\":\"Bearer\",\"id_token\":\"%s\"}"
                .formatted(signer(revendications(autorisation.nonce()))));
    }

    /** Secret partagé, ou — si un certificat est inscrit — assertion signée, et elle seule. */
    private boolean clientAuthentifie(Map<String, String> formulaire) {
        if (certificatDuClient == null) {
            return SECRET.equals(formulaire.get("client_secret"));
        }
        return !formulaire.containsKey("client_secret")
                && "urn:ietf:params:oauth:client-assertion-type:jwt-bearer".equals(formulaire.get("client_assertion_type"))
                && assertionValable(formulaire.get("client_assertion"));
    }

    private boolean assertionValable(String brute) {
        try {
            SignedJWT assertion = SignedJWT.parse(brute);
            JWTClaimsSet revendications = assertion.getJWTClaimsSet();
            String empreinte = Base64.getUrlEncoder().withoutPadding().encodeToString(
                    MessageDigest.getInstance("SHA-1").digest(certificatDuClient.getEncoded()));
            @SuppressWarnings("deprecation")
            boolean empreinteJuste = assertion.getHeader().getX509CertThumbprint() != null
                    && empreinte.equals(assertion.getHeader().getX509CertThumbprint().toString());
            return empreinteJuste && JWSAlgorithm.RS256.equals(assertion.getHeader().getAlgorithm())
                    && assertion.verify(new com.nimbusds.jose.crypto.RSASSAVerifier(
                    (java.security.interfaces.RSAPublicKey) certificatDuClient.getPublicKey()))
                    && CLIENT.equals(revendications.getIssuer()) && CLIENT.equals(revendications.getSubject())
                    && revendications.getAudience().equals(List.of(adresseDEchange()))
                    && revendications.getExpirationTime().toInstant().isAfter(horloge.instant())
                    && revendications.getJWTID() != null && assertionsVues.add(revendications.getJWTID());
        } catch (java.text.ParseException | JOSEException | NoSuchAlgorithmException
                 | java.security.cert.CertificateEncodingException illisible) {
            return false;
        }
    }

    private JWTClaimsSet revendications(String nonce) {
        Instant maintenant = horloge.instant();
        JWTClaimsSet.Builder constructeur = new JWTClaimsSet.Builder()
                .issuer(emetteur).audience(CLIENT).subject(UUID.nameUUIDFromBytes(identifiant.getBytes()).toString())
                .issueTime(Date.from(maintenant)).expirationTime(Date.from(maintenant.plus(Duration.ofHours(1))))
                .claim("auth_time", maintenant.getEpochSecond()).claim("nonce", nonce)
                .claim("preferred_username", identifiant).claim("amr", methodes);
        if (locataire != null) {
            constructeur.claim("ver", "2.0").claim("tid", tidAtteste)
                    .claim("oid", UUID.nameUUIDFromBytes(("oid:" + identifiant).getBytes()).toString())
                    .claim("groups", groupes);
        }
        return alteration.apply(constructeur).build();
    }

    private String signer(JWTClaimsSet revendications) {
        RSAKey signataire = clefDeSignature == null ? clef : clefDeSignature;
        try {
            SignedJWT jeton = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(signataire.getKeyID())
                    .build(), revendications);
            jeton.sign(new RSASSASigner(signataire));
            return jeton.serialize();
        } catch (JOSEException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static RSAKey nouvelleClef(String identifiant) {
        try {
            return new RSAKeyGenerator(2048).keyID(identifiant).generate();
        } catch (JOSEException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    static String defi(String verificateur) {
        try {
            return Base64.getUrlEncoder().withoutPadding().encodeToString(MessageDigest.getInstance("SHA-256")
                    .digest(verificateur.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }

    private static Map<String, String> decoder(String brut) {
        Map<String, String> valeurs = new TreeMap<>();
        if (brut == null || brut.isBlank()) {
            return valeurs;
        }
        for (String paire : brut.split("&")) {
            int egal = paire.indexOf('=');
            String cle = URLDecoder.decode(egal < 0 ? paire : paire.substring(0, egal), StandardCharsets.UTF_8);
            valeurs.put(cle, egal < 0 ? "" : URLDecoder.decode(paire.substring(egal + 1), StandardCharsets.UTF_8));
        }
        return valeurs;
    }

    private static void repondre(HttpExchange echange, int statut, String corps) throws IOException {
        byte[] octets = corps.getBytes(StandardCharsets.UTF_8);
        echange.getResponseHeaders().add("Content-Type", "application/json");
        echange.sendResponseHeaders(statut, octets.length);
        echange.getResponseBody().write(octets);
        echange.close();
    }
}
