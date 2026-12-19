package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.EssaiDuFournisseur;
import ca.vinaitsolution.telesoin.domain.identite.ReferenceDeSecret;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.springframework.web.client.RestClient;

/** Le contrat de l'essai de connexion joué contre l'essai OIDC, face au fournisseur simulé (US-651). */
@DisplayName("Essai de connexion OIDC face au fournisseur simulé — contrat du port (ADR-0249, US-651)")
class EssaiDuFournisseurOidcContratTest extends ContratDeLEssaiDuFournisseur {

    private static final String VARIABLE = "OIDC_SQ_CN";
    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-18T14:00:00Z"));
    private final FournisseurOidcSimule fournisseur = new FournisseurOidcSimule(horloge);

    @AfterEach
    void arreter() {
        fournisseur.close();
    }

    @Override
    protected EssaiDuFournisseur essai() {
        return new EssaiDuFournisseurOidc(new MetadonneesOidc(RestClient.create(), JsonMapper.builderWithJackson2Defaults().build(), horloge),
                new CoffreParVariablesDEnvironnement(variable -> VARIABLE.equals(variable)
                        ? FournisseurOidcSimule.SECRET : null), horloge);
    }

    private ConfigurationDeFederation configuration(String emetteur, String variable) {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Fournisseur simulé",
                URI.create(emetteur), FournisseurOidcSimule.CLIENT, new ReferenceDeSecret("env:" + variable),
                "preferred_username", List.of(), null, false, true, "exploitant", horloge.instant());
    }

    @Override
    protected ConfigurationDeFederation configurationJoignable() {
        return configuration(fournisseur.emetteur(), VARIABLE);
    }

    @Override
    protected ConfigurationDeFederation configurationInjoignable() {
        return configuration("http://127.0.0.1:1/realms/absent", VARIABLE);
    }

    @Override
    protected ConfigurationDeFederation configurationSansSecret() {
        return configuration(fournisseur.emetteur(), "OIDC_ABSENT");
    }
}
