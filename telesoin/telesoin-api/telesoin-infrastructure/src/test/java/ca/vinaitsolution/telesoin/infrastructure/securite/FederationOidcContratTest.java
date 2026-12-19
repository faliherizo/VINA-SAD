package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.domain.identite.ConfigurationDeFederation;
import ca.vinaitsolution.telesoin.domain.identite.ProtocoleDeFederation;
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

/** Le contrat du protocole de fédération joué contre l'adaptateur OIDC, face au fournisseur simulé (US-651). */
@DisplayName("Fédération OIDC face au fournisseur simulé — contrat du port (devis 18.12, US-651)")
class FederationOidcContratTest extends ContratDuProtocoleDeFederation {

    private static final String VARIABLE = "OIDC_SQ_CN";
    private final HorlogeReglable horloge = new HorlogeReglable(Instant.parse("2026-11-18T14:00:00Z"));
    private final FournisseurOidcSimule fournisseur = new FournisseurOidcSimule(horloge);
    private final FederationOidc federation;

    FederationOidcContratTest() {
        RestClient client = RestClient.create();
        ObjectMapper lecteur = JsonMapper.builderWithJackson2Defaults().build();
        MetadonneesOidc metadonnees = new MetadonneesOidc(client, lecteur, horloge);
        federation = new FederationOidc(new FederationOidc.Collaborateurs(client, lecteur, metadonnees,
                new ValidationDuJetonDIdentite(metadonnees, horloge), new CoffreParVariablesDEnvironnement(
                variable -> VARIABLE.equals(variable) ? FournisseurOidcSimule.SECRET : null),
                new AssertionDuClient(horloge, new GenerateurDEtatSecurise())),
                "https://telesoin.exemple.quebec/api/session/federation/retour");
    }

    @AfterEach
    void arreter() {
        fournisseur.close();
    }

    @Override
    protected ProtocoleDeFederation protocole() {
        return federation;
    }

    @Override
    protected ConfigurationDeFederation configuration() {
        return new ConfigurationDeFederation(new IdentifiantEtablissement("SQ-CN"), "Fournisseur simulé",
                URI.create(fournisseur.emetteur()), FournisseurOidcSimule.CLIENT, new ReferenceDeSecret("env:" + VARIABLE),
                "preferred_username", List.of(), null, false, true, "exploitant", horloge.instant());
    }

    @Override
    protected URI chezLeFournisseur(String autorisation) {
        return fournisseur.suivre(autorisation);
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
