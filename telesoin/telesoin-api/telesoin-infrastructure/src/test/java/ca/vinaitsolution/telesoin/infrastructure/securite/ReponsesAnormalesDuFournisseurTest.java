package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee.Motif;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.Curve;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.ECKeyGenerator;
import com.nimbusds.jose.jwk.gen.OctetSequenceKeyGenerator;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

/**
 * Ce qu'un fournisseur peut rendre d'anormal — documents illisibles, adresses en clair, clefs
 * symétriques ou d'une autre famille, algorithme « HS256 », réponse sans jeton — n'aboutit jamais
 * à une identité attestée (devis 18.12).
 */
@DisplayName("Réponses anormales d'un fournisseur d'identités")
class ReponsesAnormalesDuFournisseurTest {

    private static final String EMETTEUR = "https://idp.exemple.quebec";
    private static final String DECOUVERTE = EMETTEUR + "/.well-known/openid-configuration";
    private static final String CLEFS = EMETTEUR + "/clefs";
    private static final String JETON = EMETTEUR + "/jeton";
    private static final Instant MAINTENANT = Instant.parse("2026-11-18T14:00:00Z");
    private static final String NONCE = "n".repeat(43);

    private final HorlogeReglable horloge = new HorlogeReglable(MAINTENANT);
    private MockRestServiceServer serveur;
    private MetadonneesOidc metadonnees;
    private FederationOidc federation;
    private ValidationDuJetonDIdentite validation;

    @BeforeEach
    void preparer() {
        RestClient.Builder constructeur = RestClient.builder();
        serveur = MockRestServiceServer.bindTo(constructeur).build();
        RestClient client = constructeur.build();
        ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();
        metadonnees = new MetadonneesOidc(client, lecteur, horloge);
        validation = new ValidationDuJetonDIdentite(metadonnees, horloge);
        federation = new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees, validation,
                reference -> java.util.Optional.of("secret"), new AssertionDuClient(horloge, new GenerateurDEtatSecurise())),
                "https://telesoin.exemple/retour");
    }

    private static ConfigurationDeFederation configuration() {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Essai", URI.create(EMETTEUR),
                "telesoin", new ReferenceDeSecret("env:OIDC_X"), "preferred_username", List.of(), null, false, true,
                "x", MAINTENANT);
    }

    private static DemandeDeFederation demande() {
        return new DemandeDeFederation(new IdentifiantEtablissement("SQ-CN"), "e".repeat(43), NONCE, "v".repeat(43),
                DemandeDeFederation.Invite.CONNEXION, MAINTENANT, null);
    }

    private void decouverte(String corps) {
        serveur.expect(requestTo(DECOUVERTE)).andRespond(withSuccess(corps, MediaType.APPLICATION_JSON));
    }

    private void decouverteValide() {
        decouverte("""
                {"issuer":"%1$s","authorization_endpoint":"%1$s/autoriser?tenant=a","token_endpoint":"%1$s/jeton",\
                "jwks_uri":"%1$s/clefs"}""".formatted(EMETTEUR));
    }

    /** Les attentes se déclarent avant les requêtes : chaque nouvelle phase repart d'un serveur vierge. */
    private void clefs(JWKSet jeu) {
        serveur.reset();
        serveur.expect(requestTo(CLEFS)).andRespond(withSuccess(jeu.toString(false), MediaType.APPLICATION_JSON));
    }

    private static JWTClaimsSet revendications() {
        return new JWTClaimsSet.Builder().issuer(EMETTEUR).audience("telesoin").issueTime(Date.from(MAINTENANT))
                .expirationTime(Date.from(MAINTENANT.plusSeconds(600))).claim("nonce", NONCE)
                .claim("preferred_username", "inf.tremblay").build();
    }

    private static String signe(RSAKey clef, String identifiant) throws Exception {
        SignedJWT jeton = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID(identifiant).build(),
                revendications());
        jeton.sign(new RSASSASigner(clef));
        return jeton.serialize();
    }

    private void refuse(Motif motif, Runnable action) {
        assertThatThrownBy(action::run).isInstanceOf(AttestationRefusee.class)
                .extracting(erreur -> ((AttestationRefusee) erreur).motif()).isEqualTo(motif);
    }

    private MetadonneesOidc.Points points() {
        decouverteValide();
        return metadonnees.points(URI.create(EMETTEUR));
    }

    @Test
    @DisplayName("découverte illisible, vide, ou désignant des adresses en clair : refusée")
    void decouvertesInvalides() {
        decouverte("pas du json");
        refuse(Motif.DECOUVERTE_INVALIDE, () -> metadonnees.points(URI.create(EMETTEUR)));
        serveur.reset();
        serveur.expect(requestTo(DECOUVERTE)).andRespond(withSuccess());
        refuse(Motif.DECOUVERTE_INVALIDE, () -> metadonnees.points(URI.create(EMETTEUR)));
        serveur.reset();
        decouverte("{\"issuer\":\"%1$s\",\"authorization_endpoint\":\"http://idp.exemple.quebec/a\"}"
                .formatted(EMETTEUR));
        refuse(Motif.DECOUVERTE_INVALIDE, () -> metadonnees.points(URI.create(EMETTEUR)));
        serveur.reset();
        decouverte("{\"issuer\":\"%1$s\",\"authorization_endpoint\":\"https://idp exemple\"}".formatted(EMETTEUR));
        refuse(Motif.DECOUVERTE_INVALIDE, () -> metadonnees.points(URI.create(EMETTEUR + "/")));
    }

    @Test
    @DisplayName("l'adresse d'autorisation garde sa propre requête")
    void autorisationAvecRequete() {
        decouverteValide();
        assertThat(federation.adresseDAutorisation(configuration(), demande()))
                .startsWith(EMETTEUR + "/autoriser?tenant=a&response_type=code");
    }

    @Test
    @DisplayName("jeu de clefs illisible : refusé")
    void clefsIllisibles() {
        MetadonneesOidc.Points points = points();
        serveur.reset();
        serveur.expect(requestTo(CLEFS)).andRespond(withSuccess("{", MediaType.APPLICATION_JSON));
        refuse(Motif.DECOUVERTE_INVALIDE, () -> metadonnees.clef(points.clefs(), "k"));
    }

    @Test
    @DisplayName("sans identifiant de clef : une clef publiée unique convient, plusieurs non")
    void sansIdentifiant() throws Exception {
        RSAKey unique = new RSAKeyGenerator(2048).keyID("k1").generate();
        MetadonneesOidc.Points points = points();
        clefs(new JWKSet(unique.toPublicJWK()));
        assertThat(metadonnees.clef(points.clefs(), null).getKeyID()).isEqualTo("k1");
        horloge.avancer(java.time.Duration.ofHours(2));
        RSAKey seconde = new RSAKeyGenerator(2048).keyID("k2").generate();
        clefs(new JWKSet(List.of(unique.toPublicJWK(), seconde.toPublicJWK())));
        refuse(Motif.CLEF_INCONNUE, () -> metadonnees.clef(points.clefs(), null));
    }

    @Test
    @DisplayName("algorithme HMAC, clef symétrique publiée, clef d'une autre famille : refusés")
    void clefsEtAlgorithmes() throws Exception {
        MetadonneesOidc.Points points = points();
        OctetSequenceKey symetrique = new OctetSequenceKeyGenerator(256).keyID("oct").generate();
        SignedJWT hmac = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.HS256).keyID("oct").build(),
                revendications());
        hmac.sign(new MACSigner(symetrique));
        refuse(Motif.ALGORITHME_REFUSE, () -> validation.valider(hmac.serialize(), configuration(), demande(),
                points));

        RSAKey rsa = new RSAKeyGenerator(2048).keyID("oct").generate();
        clefs(new JWKSet(symetrique));
        String jeton = signe(rsa, "oct");
        refuse(Motif.CLEF_INCONNUE, () -> validation.valider(jeton, configuration(), demande(), points));

        horloge.avancer(java.time.Duration.ofHours(2));
        clefs(new JWKSet(new ECKeyGenerator(Curve.P_256).keyID("oct").generate().toPublicJWK()));
        refuse(Motif.SIGNATURE_INVALIDE, () -> validation.valider(jeton, configuration(), demande(), points));
    }

    @Test
    @DisplayName("jeton illisible ou aux revendications illisibles : refusé")
    void jetonsIllisibles() throws Exception {
        MetadonneesOidc.Points points = points();
        refuse(Motif.JETON_ILLISIBLE, () -> validation.valider("a.b", configuration(), demande(), points));
        refuse(Motif.JETON_ILLISIBLE, () -> validation.valider("eyJhbGciOiJub25lIn0.e30.", configuration(),
                demande(), points));
        // Signature juste sur une charge qui n'est pas un ensemble de revendications.
        RSAKey clef = new RSAKeyGenerator(2048).keyID("k").generate();
        com.nimbusds.jose.JWSObject objet = new com.nimbusds.jose.JWSObject(
                new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("k").build(), new com.nimbusds.jose.Payload("[1]"));
        objet.sign(new RSASSASigner(clef));
        clefs(new JWKSet(clef.toPublicJWK()));
        refuse(Motif.JETON_ILLISIBLE, () -> validation.valider(objet.serialize(), configuration(), demande(), points));
    }

    @Test
    @DisplayName("échange : erreur du fournisseur, réponse vide, illisible ou sans jeton d'identité")
    void echanges() {
        decouverteValide();
        serveur.expect(requestTo(JETON)).andRespond(withServerError());
        serveur.expect(requestTo(JETON)).andRespond(withSuccess());
        serveur.expect(requestTo(JETON)).andRespond(withSuccess("<html>", MediaType.TEXT_HTML));
        serveur.expect(requestTo(JETON)).andRespond(withSuccess("{\"id_token\":\" \"}", MediaType.APPLICATION_JSON));
        serveur.expect(requestTo(JETON)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));
        serveur.expect(requestTo(JETON)).andRespond(requete -> {
            throw new java.io.IOException("connexion coupée");
        });
        refuse(Motif.ECHANGE_REFUSE, () -> federation.attester(configuration(), demande(), "code"));
        for (int essai = 0; essai < 4; essai++) {
            refuse(Motif.JETON_ABSENT, () -> federation.attester(configuration(), demande(), "code"));
        }
        refuse(Motif.FOURNISSEUR_INJOIGNABLE, () -> federation.attester(configuration(), demande(), "code"));
        serveur.verify();
    }

    @Test
    @DisplayName("défi PKCE : S256 selon la RFC 7636, et refus net d'un algorithme indisponible")
    void defi() {
        // Vecteur de l'annexe B de la RFC 7636.
        assertThat(FederationOidc.defi("dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"))
                .isEqualTo("E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM");
        assertThatThrownBy(() -> FederationOidc.empreinte("x", "INEXISTANT"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("INEXISTANT");
    }

    @Test
    @DisplayName("le coffre par variables d'environnement ne rend ni l'absent ni le vide")
    void coffre() {
        CoffreParVariablesDEnvironnement coffre = new CoffreParVariablesDEnvironnement(
                Map.of("OIDC_PLEIN", "valeur", "OIDC_VIDE", " ")::get);
        assertThat(coffre.reveler(new ReferenceDeSecret("env:OIDC_PLEIN"))).contains("valeur");
        assertThat(coffre.reveler(new ReferenceDeSecret("env:OIDC_VIDE"))).isEmpty();
        assertThat(coffre.reveler(new ReferenceDeSecret("env:OIDC_ABSENT"))).isEmpty();
    }
}
