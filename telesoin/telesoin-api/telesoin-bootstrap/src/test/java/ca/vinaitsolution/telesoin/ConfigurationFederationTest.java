package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.identite.ImpositionsDuSecondFacteur;
import ca.vinaitsolution.telesoin.application.identite.ReglesDeConnexion;
import ca.vinaitsolution.telesoin.application.identite.TropDeTentatives;
import ca.vinaitsolution.telesoin.domain.identite.AttestationRefusee;
import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DemandeDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.DepotAccesLocaux;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import ca.vinaitsolution.telesoin.infrastructure.securite.GenerateurDEtatSecurise;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.mock.env.MockEnvironment;

@DisplayName("Câblage des identités et accès (ADR-0025)")
class ConfigurationFederationTest {

    private final ConfigurationFederation configuration = new ConfigurationFederation();

    @Test
    @DisplayName("lever le second facteur imposé est refusé en production, admis ailleurs")
    void secondFacteurImposeEnProduction() {
        MockEnvironment production = new MockEnvironment();
        production.setActiveProfiles("prod");
        DepotAccesLocaux accesLocaux = Mockito.mock(DepotAccesLocaux.class);
        assertThatThrownBy(() -> configuration.reglesDeConnexion(null, accesLocaux, false, production, "",
                Clock.systemUTC(), ImpositionsDuSecondFacteur.AUCUNE)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("18.5");
        assertThat(configuration.reglesDeConnexion(null, accesLocaux, true, production, "", Clock.systemUTC(),
                ImpositionsDuSecondFacteur.AUCUNE)).isInstanceOf(ReglesDeConnexion.class);
        assertThat(configuration.reglesDeConnexion(null, accesLocaux, false, new MockEnvironment(), "",
                Clock.systemUTC(), ImpositionsDuSecondFacteur.AUCUNE)).isNotNull();
    }

    @Test
    @DisplayName("la limitation de débit suit les propriétés de la plateforme")
    void debit() {
        var frein = configuration.freinDesTentatives(
                new ConfigurationHauteDisponibilite().tentativesDeLInstance(Clock.systemUTC()), 1, 5, 9, 15);
        frein.exiger("10.0.0.1", "a");
        assertThatThrownBy(() -> frein.exiger("10.0.0.1", "b")).isInstanceOf(TropDeTentatives.class);
    }

    @Test
    @DisplayName("TI-SSRF-01 : hors développement et essai, un émetteur saisi sur la boucle locale n'est jamais joint")
    void emetteurInterneJamaisJoint() throws IOException {
        AtomicInteger visites = new AtomicInteger();
        HttpServer interne = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        interne.createContext("/", echange -> {
            visites.incrementAndGet();
            echange.sendResponseHeaders(404, -1);
            echange.close();
        });
        interne.start();
        try {
            Instant maintenant = Instant.now();
            IdentifiantEtablissement ici = new IdentifiantEtablissement("SSRF");
            ConfigurationDeFederation saisie = new ConfigurationDeFederation(ici, "Fournisseur piégé",
                    URI.create("http://127.0.0.1:" + interne.getAddress().getPort()), "telesoin",
                    new ReferenceDeSecret("env:SECRET_SSRF"), "preferred_username", List.of(), null, false, true,
                    "exploitant", maintenant);
            DemandeDeFederation demande = new DemandeDeFederation(ici, "etat-" + "x".repeat(40),
                    "nonce-" + "x".repeat(40), "v".repeat(43), DemandeDeFederation.Invite.CONNEXION, maintenant, null);

            ProtocoleDeFederation garde = configuration.protocoleDeFederation(JsonMapper.builderWithJackson2Defaults().build(),
                    reference -> Optional.empty(), Clock.systemUTC(),
                    configuration.metadonneesOidc(JsonMapper.builderWithJackson2Defaults().build(), Clock.systemUTC(), false),
                    new GenerateurDEtatSecurise(), "https://telesoin.exemple/retour", false);
            assertThatThrownBy(() -> garde.adresseDAutorisation(saisie, demande))
                    .isInstanceOf(AttestationRefusee.class)
                    .extracting(refus -> ((AttestationRefusee) refus).motif())
                    .isEqualTo(AttestationRefusee.Motif.FOURNISSEUR_INJOIGNABLE);
            assertThat(visites).as("aucune requête n'atteint le service interne").hasValue(0);

            ProtocoleDeFederation essai = configuration.protocoleDeFederation(JsonMapper.builderWithJackson2Defaults().build(),
                    reference -> Optional.empty(), Clock.systemUTC(),
                    configuration.metadonneesOidc(JsonMapper.builderWithJackson2Defaults().build(), Clock.systemUTC(), true),
                    new GenerateurDEtatSecurise(), "https://telesoin.exemple/retour", true);
            assertThatThrownBy(() -> essai.adresseDAutorisation(saisie, demande))
                    .isInstanceOf(AttestationRefusee.class);
            assertThat(visites).as("témoin : en essai, la boucle locale est jointe").hasValue(1);
        } finally {
            interne.stop(0);
        }
    }
}
