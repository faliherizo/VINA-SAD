package ca.vinaitsolution.telesoin.infrastructure.securite.externe;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.ClientAuthentifie;
import ca.vinaitsolution.telesoin.application.clientexterne.AuthentifierLesClientsExternes.JetonPresente;
import ca.vinaitsolution.telesoin.domain.clientexterne.IdentifiantDeClient;
import ca.vinaitsolution.telesoin.domain.clientexterne.JetonRefuse;
import ca.vinaitsolution.telesoin.domain.clientexterne.ScopeDEchange;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.CloisonnementDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.PorteeDeLaBase;
import ca.vinaitsolution.telesoin.infrastructure.securite.UtilisateurTelesoin;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@DisplayName("Traduction d'un jeton vérifié en client externe authentifié (ADR-0096)")
class ConversionDuJetonExterneTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    private final AuthentifierLesClientsExternes authentifier = mock(AuthentifierLesClientsExternes.class);
    private final CloisonnementDeLaBase cloisonnement = new CloisonnementDeLaBase(new ca.vinaitsolution.telesoin.infrastructure.cloisonnement.ContexteSessionPostgres(""));
    private final CertificatDuClient certificat = new CertificatDuClient(Optional.of("X-Certificat"));

    /** La conversion précède toute identité : un fil qui en porterait une ne vérifierait pas ce cas. */
    @BeforeEach
    @AfterEach
    void nettoyer() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private static Jwt jwt(Map<String, Object> revendications) {
        Jwt.Builder constructeur = Jwt.withTokenValue("jeton").header("alg", "RS256")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60));
        revendications.forEach(constructeur::claim);
        return constructeur.build();
    }

    private void admettre(ScopeDEchange... scopes) {
        when(authentifier.authentifier(any())).thenReturn(new ClientAuthentifie(
                new IdentifiantDeClient("partenaire-alpha"), ICI, "svc.alpha", EnumSet.of(Role.ROLE_TS_INTERVENANT),
                "Service alpha — client partenaire-alpha", scopes(scopes)));
    }

    private static java.util.Set<ScopeDEchange> scopes(ScopeDEchange... scopes) {
        return java.util.Set.of(scopes);
    }

    @Test
    @DisplayName("le titulaire est le compte de service de l'établissement enregistré; les autorités, les scopes accordés")
    void admis() {
        admettre(ScopeDEchange.PIECES_DEPOSER, ScopeDEchange.DEMANDES_LIRE);
        AtomicReference<PorteeDeLaBase> portee = new AtomicReference<>();
        when(authentifier.authentifier(any())).thenAnswer(appel -> {
            portee.set(cloisonnement.courante());
            return new ClientAuthentifie(new IdentifiantDeClient("partenaire-alpha"), ICI, "svc.alpha",
                    EnumSet.of(Role.ROLE_TS_INTERVENANT), "Service alpha",
                    EnumSet.of(ScopeDEchange.PIECES_DEPOSER, ScopeDEchange.DEMANDES_LIRE));
        });
        ConversionDuJetonExterne conversion = new ConversionDuJetonExterne(authentifier, cloisonnement, certificat,
                Optional::empty);

        AbstractAuthenticationToken authentification = conversion.convert(jwt(Map.of("client_id", "partenaire-alpha",
                "azp", "autre", "scope", "telesoin.demandes.lire  telesoin.pieces.deposer")));

        assertThat(authentification).isInstanceOf(AuthentificationDuClientExterne.class);
        AuthentificationDuClientExterne client = (AuthentificationDuClientExterne) authentification;
        assertThat(client.isAuthenticated()).isTrue();
        assertThat(client.client()).isEqualTo("partenaire-alpha");
        assertThat(client.getCredentials()).isEqualTo("");
        assertThat(client.getPrincipal()).isEqualTo(new UtilisateurTelesoin("svc.alpha", ICI,
                EnumSet.of(Role.ROLE_TS_INTERVENANT), "Service alpha"));
        assertThat(client.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .containsExactly("SCOPE_telesoin.demandes.lire", "SCOPE_telesoin.pieces.deposer");
        assertThat(portee.get()).as("la lecture du client précède l'établissement : contournement nommé")
                .isEqualTo(new PorteeDeLaBase.HorsCloisonnement(
                        ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement.AUTHENTIFICATION));
        ArgumentCaptor<JetonPresente> presente = ArgumentCaptor.forClass(JetonPresente.class);
        verify(authentifier).authentifier(presente.capture());
        assertThat(presente.getValue().client()).isEqualTo("partenaire-alpha");
        assertThat(presente.getValue().scopes()).containsExactly("telesoin.demandes.lire", "telesoin.pieces.deposer");
        assertThat(presente.getValue().empreinteLiee()).isEmpty();
        assertThat(presente.getValue().empreintePresentee()).isEmpty();
    }

    @Test
    @DisplayName("lit azp à défaut de client_id, scp à défaut de scope, cnf.x5t#S256 et le certificat de la requête")
    void revendicationsDeRepli() {
        admettre();
        MockHttpServletRequest requete = new MockHttpServletRequest();
        requete.addHeader("X-Certificat", CertificatDuClientTest.pemEncodePourLUrl());
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(requete));
        ConversionDuJetonExterne conversion = new ConversionDuJetonExterne(authentifier, cloisonnement, certificat);

        AbstractAuthenticationToken authentification = conversion.convert(jwt(Map.of("azp", "partenaire-alpha",
                "scp", List.of("telesoin.demandes.lire"), "cnf", Map.of("x5t#S256", CertificatDuClientTest.EMPREINTE))));

        assertThat(authentification.getAuthorities()).isEmpty();
        ArgumentCaptor<JetonPresente> presente = ArgumentCaptor.forClass(JetonPresente.class);
        verify(authentifier).authentifier(presente.capture());
        assertThat(presente.getValue().client()).isEqualTo("partenaire-alpha");
        assertThat(presente.getValue().scopes()).containsExactly("telesoin.demandes.lire");
        assertThat(presente.getValue().empreinteLiee()).contains(CertificatDuClientTest.EMPREINTE);
        assertThat(presente.getValue().empreintePresentee()).contains(CertificatDuClientTest.EMPREINTE);
    }

    @Test
    @DisplayName("sans scope, sans requête courante : rien n'est demandé, aucun certificat n'est présenté")
    void sansRien() {
        admettre();
        ConversionDuJetonExterne conversion = new ConversionDuJetonExterne(authentifier, cloisonnement, certificat);

        conversion.convert(jwt(Map.of("azp", "partenaire-alpha", "cnf", Map.of("autre", "x"))));

        ArgumentCaptor<JetonPresente> presente = ArgumentCaptor.forClass(JetonPresente.class);
        verify(authentifier).authentifier(presente.capture());
        assertThat(presente.getValue().scopes()).isEmpty();
        assertThat(presente.getValue().empreinteLiee()).isEmpty();
        assertThat(presente.getValue().empreintePresentee()).isEmpty();
    }

    @Test
    @DisplayName("un client refusé devient un jeton invalide (401), sans motif dans la réponse")
    void refus() {
        when(authentifier.authentifier(any())).thenThrow(new JetonRefuse(JetonRefuse.Motif.CLIENT_REVOQUE));
        HttpServletRequest requete = new MockHttpServletRequest();
        ConversionDuJetonExterne conversion = new ConversionDuJetonExterne(authentifier, cloisonnement, certificat,
                () -> Optional.of(requete));

        assertThatThrownBy(() -> conversion.convert(jwt(Map.of("azp", "x"))))
                .isInstanceOf(InvalidBearerTokenException.class).hasMessageNotContaining("REVOQUE");
        assertThat(ConversionDuJetonExterne.autorite(ScopeDEchange.MANDATS_ECHANGER))
                .isEqualTo("SCOPE_telesoin.mandats.echanger");
    }
}
