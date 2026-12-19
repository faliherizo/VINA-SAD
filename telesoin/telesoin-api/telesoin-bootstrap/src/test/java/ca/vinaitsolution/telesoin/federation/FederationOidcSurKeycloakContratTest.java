package ca.vinaitsolution.telesoin.federation;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.securite.AssertionDuClient;
import ca.vinaitsolution.telesoin.infrastructure.securite.CoffreParVariablesDEnvironnement;
import ca.vinaitsolution.telesoin.infrastructure.securite.ContratDuProtocoleDeFederation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FederationOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.GenerateurDEtatSecurise;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.ValidationDuJetonDIdentite;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.web.client.RestClient;
import org.testcontainers.DockerClientFactory;

/**
 * US-651 — le contrat du protocole de fédération joué contre l'adaptateur OIDC de production face à Keycloak réel
 * ({@code quay.io/keycloak/keycloak}), royaume {@code entra-simule-sq-cn} du bac à sable : la doublure d'Entra ID
 * employée aussi par la démo OVH (US-631). Le navigateur est le client HTTP de {@link FederationEntraSurKeycloakTest},
 * qui remplit le vrai formulaire de connexion.
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Fédération OIDC face à Keycloak réel (royaume Entra simulé) — contrat du port (US-651)")
class FederationOidcSurKeycloakContratTest extends ContratDuProtocoleDeFederation {

    private static final String VARIABLE = "OIDC_ENTRA_CN";
    private static final String SECRET_DU_BAC_A_SABLE = "bac-a-sable-secret-entra-sq-cn-non-confidentiel";
    private final Clock horloge = Clock.systemUTC();
    private final FederationOidc federation;

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    FederationOidcSurKeycloakContratTest() {
        RestClient client = RestClient.create();
        ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();
        MetadonneesOidc metadonnees = new MetadonneesOidc(client, lecteur, horloge);
        federation = new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), new CoffreParVariablesDEnvironnement(
                variable -> VARIABLE.equals(variable) ? SECRET_DU_BAC_A_SABLE : null),
                new AssertionDuClient(horloge, new GenerateurDEtatSecurise())), FederationEntraSurKeycloakTest.RETOUR);
    }

    @Override
    protected ProtocoleDeFederation protocole() {
        return federation;
    }

    @Override
    protected ConfigurationDeFederation configuration() {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Entra ID simulé",
                URI.create(FederationEntraSurKeycloakTest.emetteur("entra-simule-sq-cn")), "telesoin",
                new ReferenceDeSecret("env:" + VARIABLE), "preferred_username", List.of(), null, false, true,
                "exploitant", horloge.instant());
    }

    @Override
    protected URI chezLeFournisseur(String autorisation) {
        try {
            return FederationEntraSurKeycloakTest.chezKeycloak(URI.create(autorisation), "inf.tremblay");
        } catch (Exception echec) {
            throw new IllegalStateException(echec);
        }
    }

    @Override
    protected String identifiantAttendu() {
        return "inf.tremblay";
    }

    @Override
    protected Instant maintenant() {
        return horloge.instant();
    }
}
