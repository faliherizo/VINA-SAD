package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur.Resultat;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur.Verification;
import ca.vinaitsolution.telesoin.domain.identite.LocataireEntra;
import ca.vinaitsolution.telesoin.domain.identite.MethodeDAuthentificationDuClient;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.identite.VerificationDuFournisseur;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * L'essai de connexion de l'écran d'exploitation (ADR-0249) : chaque vérification dit vrai, dans l'ordre où un
 * aller-retour en aurait besoin — et un échec n'interrompt pas les suivantes, pour que l'écran montre tout à corriger.
 */
@DisplayName("Essai de connexion d'un fournisseur OpenID Connect (ADR-0249)")
class EssaiDuFournisseurOidcTest {

    private static final String LOCATAIRE = "9b2f4c1e-0d3a-4e5b-8c7d-6f1a2b3c4d5e";
    private static final String VARIABLE = "OIDC_SQ_CN";

    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-18T14:00:00Z"));
    private final Map<String, String> environnement = new HashMap<>();
    private final EssaiDuFournisseurOidc essai = new EssaiDuFournisseurOidc(
            new MetadonneesOidc(RestClient.create(), JsonMapper.builderWithJackson2Defaults().build(), horloge),
            new CoffreParVariablesDEnvironnement(environnement::get), horloge);
    private FournisseurOidcSimule fournisseur;
    private HttpServer serveur;

    @AfterEach
    void arreter() {
        if (fournisseur != null) {
            fournisseur.close();
        }
        if (serveur != null) {
            serveur.stop(0);
        }
    }

    private static ConfigurationDeFederation configuration(String emetteur, MethodeDAuthentificationDuClient methode,
                                                           String locataire) {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Entra ID", URI.create(emetteur),
                FournisseurOidcSimule.CLIENT, new ReferenceDeSecret("env:" + VARIABLE), "preferred_username",
                List.of(), null, false, false, "exploitant", Instant.parse("2026-11-18T14:00:00Z"), methode,
                LocataireEntra.ouAucun(locataire), false);
    }

    private static Map<VerificationDuFournisseur, Verification> parCode(Resultat resultat) {
        Map<VerificationDuFournisseur, Verification> parCode = new java.util.LinkedHashMap<>();
        resultat.verifications().forEach(verification -> parCode.put(verification.code(), verification));
        return parCode;
    }

    /** Un fournisseur dont la découverte est valable, mais dont l'adresse des clefs rend ce qu'on lui dit. */
    private String clefsDefaillantes(int statut, String corps) throws IOException {
        serveur = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String emetteur = "http://127.0.0.1:" + serveur.getAddress().getPort() + "/realms/defaillant";
        serveur.createContext("/realms/defaillant/.well-known/openid-configuration", echange -> {
            byte[] document = ("{\"issuer\":\"%1$s\",\"authorization_endpoint\":\"%1$s/autoriser\","
                    + "\"token_endpoint\":\"%1$s/jeton\",\"jwks_uri\":\"%1$s/clefs\"}").formatted(emetteur)
                    .getBytes(StandardCharsets.UTF_8);
            echange.getResponseHeaders().add("Content-Type", "application/json");
            echange.sendResponseHeaders(200, document.length);
            echange.getResponseBody().write(document);
            echange.close();
        });
        serveur.createContext("/realms/defaillant/clefs", echange -> {
            byte[] reponse = corps.getBytes(StandardCharsets.UTF_8);
            echange.sendResponseHeaders(statut, reponse.length);
            echange.getResponseBody().write(reponse);
            echange.close();
        });
        serveur.start();
        return emetteur;
    }

    @Test
    @DisplayName("Entra ID par certificat : découverte, clefs, locataire, identifiants et échéance — tout réussit")
    void reussi() {
        fournisseur = new FournisseurOidcSimule(horloge, LOCATAIRE);
        Instant echeance = horloge.instant().plus(Duration.ofDays(200));
        environnement.put(VARIABLE, new CertificatDEssai(echeance).pem());
        Resultat resultat = essai.essayer(configuration(fournisseur.emetteur(),
                MethodeDAuthentificationDuClient.CERTIFICAT, LOCATAIRE));
        assertThat(resultat.reussi()).isTrue();
        assertThat(resultat.verifications()).extracting(Verification::code).containsExactly(
                VerificationDuFournisseur.DECOUVERTE, VerificationDuFournisseur.CLEFS_PUBLIEES,
                VerificationDuFournisseur.LOCATAIRE, VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT,
                VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT);
        Map<VerificationDuFournisseur, Verification> lues = parCode(resultat);
        assertThat(lues.get(VerificationDuFournisseur.DECOUVERTE).detail()).isEqualTo(fournisseur.emetteur());
        assertThat(lues.get(VerificationDuFournisseur.CLEFS_PUBLIEES).detail()).isEqualTo("1");
        assertThat(lues.get(VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT).detail()).isEqualTo(echeance.toString());
    }

    @Test
    @DisplayName("certificat à moins de 30 jours de son échéance : signalé, le reste réussit")
    void echeanceProche() {
        fournisseur = new FournisseurOidcSimule(horloge, LOCATAIRE);
        environnement.put(VARIABLE, new CertificatDEssai(horloge.instant().plus(Duration.ofDays(10))).pem());
        Map<VerificationDuFournisseur, Verification> lues = parCode(essai.essayer(configuration(
                fournisseur.emetteur(), MethodeDAuthentificationDuClient.CERTIFICAT, LOCATAIRE)));
        assertThat(lues.get(VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT).reussie()).isFalse();
        assertThat(lues.get(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT).reussie()).isTrue();
    }

    @Test
    @DisplayName("certificat illisible ou absent du coffre : le motif est nommé, l'échéance inconnue")
    void certificatIllisibleOuAbsent() {
        fournisseur = new FournisseurOidcSimule(horloge, LOCATAIRE);
        ConfigurationDeFederation configuration = configuration(fournisseur.emetteur(),
                MethodeDAuthentificationDuClient.CERTIFICAT, LOCATAIRE);
        environnement.put(VARIABLE, "pas un certificat");
        Map<VerificationDuFournisseur, Verification> lues = parCode(essai.essayer(configuration));
        assertThat(lues.get(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT))
                .isEqualTo(new Verification(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT, false,
                        "CERTIFICAT_ILLISIBLE"));
        assertThat(lues.get(VerificationDuFournisseur.ECHEANCE_DU_CERTIFICAT).reussie()).isFalse();
        environnement.remove(VARIABLE);
        assertThat(parCode(essai.essayer(configuration)).get(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT)
                .detail()).isEqualTo("SECRET_INDISPONIBLE");
    }

    @Test
    @DisplayName("secret partagé : présence au coffre seulement, ni locataire ni échéance si rien n'est déclaré")
    void secretPartage() {
        fournisseur = new FournisseurOidcSimule(horloge);
        ConfigurationDeFederation configuration = configuration(fournisseur.emetteur(),
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, null);
        Resultat sansSecret = essai.essayer(configuration);
        assertThat(sansSecret.reussi()).isFalse();
        assertThat(sansSecret.verifications()).extracting(Verification::code).containsExactly(
                VerificationDuFournisseur.DECOUVERTE, VerificationDuFournisseur.CLEFS_PUBLIEES,
                VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT);
        environnement.put(VARIABLE, FournisseurOidcSimule.SECRET);
        assertThat(essai.essayer(configuration).reussi()).isTrue();
    }

    @Test
    @DisplayName("un locataire déclaré que l'émetteur découvert ne nomme pas : vérification échouée")
    void locataireNonNomme() {
        fournisseur = new FournisseurOidcSimule(horloge);
        environnement.put(VARIABLE, FournisseurOidcSimule.SECRET);
        Verification locataire = parCode(essai.essayer(configuration(fournisseur.emetteur(),
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, LOCATAIRE))).get(VerificationDuFournisseur.LOCATAIRE);
        assertThat(locataire).isEqualTo(new Verification(VerificationDuFournisseur.LOCATAIRE, false, LOCATAIRE));
    }

    @Test
    @DisplayName("découverte injoignable : ni clefs ni locataire ne peuvent réussir, les identifiants sont tout de même vus")
    void decouverteImpossible() throws IOException {
        int fermee;
        try (var prise = new java.net.ServerSocket(0)) {
            fermee = prise.getLocalPort();
        }
        environnement.put(VARIABLE, FournisseurOidcSimule.SECRET);
        Map<VerificationDuFournisseur, Verification> lues = parCode(essai.essayer(configuration(
                "http://127.0.0.1:" + fermee + "/" + LOCATAIRE + "/v2.0", MethodeDAuthentificationDuClient.SECRET_PARTAGE,
                LOCATAIRE)));
        assertThat(lues.get(VerificationDuFournisseur.DECOUVERTE).reussie()).isFalse();
        assertThat(lues.get(VerificationDuFournisseur.DECOUVERTE).detail()).isNotBlank();
        assertThat(lues.get(VerificationDuFournisseur.CLEFS_PUBLIEES))
                .isEqualTo(new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, null));
        assertThat(lues.get(VerificationDuFournisseur.LOCATAIRE).reussie()).isFalse();
        assertThat(lues.get(VerificationDuFournisseur.IDENTIFIANTS_DU_CLIENT).reussie()).isTrue();
    }

    @Test
    @DisplayName("aucune clef publiée, ou un jeu de clefs illisible : la vérification des clefs échoue")
    void clefsAbsentesOuIllisibles() throws IOException {
        ConfigurationDeFederation vide = configuration(clefsDefaillantes(200, "{\"keys\":[]}"),
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, null);
        assertThat(parCode(essai.essayer(vide)).get(VerificationDuFournisseur.CLEFS_PUBLIEES))
                .isEqualTo(new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, "0"));
        serveur.stop(0);
        ConfigurationDeFederation illisible = configuration(clefsDefaillantes(200, "pas du JSON"),
                MethodeDAuthentificationDuClient.SECRET_PARTAGE, null);
        assertThat(parCode(essai.essayer(illisible)).get(VerificationDuFournisseur.CLEFS_PUBLIEES))
                .isEqualTo(new Verification(VerificationDuFournisseur.CLEFS_PUBLIEES, false, "DECOUVERTE_INVALIDE"));
    }
}
