package ca.vinaitsolution.telesoin.federation;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.securite.CoffreParVariablesDEnvironnement;
import ca.vinaitsolution.telesoin.infrastructure.securite.ContratDeLEssaiDuFournisseur;
import ca.vinaitsolution.telesoin.infrastructure.securite.EssaiDuFournisseurOidc;
import ca.vinaitsolution.telesoin.infrastructure.securite.MetadonneesOidc;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Clock;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.condition.EnabledIf;
import org.springframework.web.client.RestClient;
import org.testcontainers.DockerClientFactory;

/**
 * US-651 — le contrat de l'essai de connexion joué contre l'essai OIDC de production face à Keycloak réel, royaume
 * {@code entra-simule-sq-cn} : la doublure d'Entra ID du bac à sable et de la démo OVH (US-631).
 */
@EssaiDIntegration
@EnabledIf("dockerDisponible")
@DisplayName("Essai de connexion OIDC face à Keycloak réel (royaume Entra simulé) — contrat du port (US-651)")
class EssaiDuFournisseurSurKeycloakContratTest extends ContratDeLEssaiDuFournisseur {

    private static final String VARIABLE = "OIDC_ENTRA_CN";
    private final Clock horloge = Clock.systemUTC();

    static boolean dockerDisponible() {
        return DockerClientFactory.instance().isDockerAvailable();
    }

    @Override
    protected EssaiDuFournisseur essai() {
        return new EssaiDuFournisseurOidc(new MetadonneesOidc(RestClient.create(), JsonMapper.builderWithJackson2Defaults().build(), horloge),
                new CoffreParVariablesDEnvironnement(variable -> VARIABLE.equals(variable)
                        ? "bac-a-sable-secret-entra-sq-cn-non-confidentiel" : null), horloge);
    }

    private ConfigurationDeFederation configuration(String emetteur, String variable) {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Entra ID simulé",
                URI.create(emetteur), "telesoin", new ReferenceDeSecret("env:" + variable), "preferred_username",
                List.of(), null, false, true, "exploitant", horloge.instant());
    }

    @Override
    protected ConfigurationDeFederation configurationJoignable() {
        return configuration(FederationEntraSurKeycloakTest.emetteur("entra-simule-sq-cn"), VARIABLE);
    }

    @Override
    protected ConfigurationDeFederation configurationInjoignable() {
        return configuration("http://127.0.0.1:1/realms/absent", VARIABLE);
    }

    @Override
    protected ConfigurationDeFederation configurationSansSecret() {
        return configuration(FederationEntraSurKeycloakTest.emetteur("entra-simule-sq-cn"), "OIDC_ABSENT");
    }
}
