package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import tools.jackson.databind.JsonNode;
import java.time.Clock;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * VinaSign, en mode « empreinte » (VS-ADR-005, ADR-0093) : Télésoin n'envoie que l'empreinte SHA-256 du contenu
 * canonique; VinaSign la scelle de son cachet (CMS détaché CAdES, horodaté RFC 3161) et consigne l'événement.
 * Télésoin conserve la signature à côté de l'acte. La vérification est publique : l'empreinte recalculée et la
 * signature suffisent, sans jeton.
 */
public final class SignatureElectroniqueVinaSign implements ServiceDeSignatureElectronique {

    public static final String FOURNISSEUR = "vinasign";

    private final AccesVinaSign acces;
    private final JetonsVinaSign jetons;
    private final RestClient client;
    private final Clock horloge;

    public SignatureElectroniqueVinaSign(AccesVinaSign acces, JetonsVinaSign jetons, RestClient client, Clock horloge) {
        this.acces = acces;
        this.jetons = jetons;
        this.client = client;
        this.horloge = horloge;
    }

    @Override
    public String fournisseur() {
        return FOURNISSEUR;
    }

    @Override
    public boolean horodate() {
        return true;
    }

    @Override
    public SceauElectronique sceller(EmpreinteDuContenu empreinte) {
        JsonNode signature = appeler(() -> client.post().uri(acces.serveur().resolve("/api/v1/empreintes/signature"))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + jetons.jeton())
                .contentType(MediaType.APPLICATION_JSON).body(Map.of("sha256", empreinte.hex()))
                .retrieve().body(JsonNode.class));
        String cms = signature.path("cms").asString();
        if (cms.isEmpty()) {
            throw new SignatureElectroniqueIndisponible("VinaSign n'a rendu aucune signature pour cette empreinte.");
        }
        return new SceauElectronique(FOURNISSEUR, empreinte, Optional.of(cms), signature.path("horodatee").asBoolean(),
                horloge.instant());
    }

    @Override
    public VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau) {
        if (!sceau.estDe(FOURNISSEUR)) {
            throw new SceauDUnAutreFournisseur(sceau, FOURNISSEUR);
        }
        JsonNode rapport = appeler(() -> client.post().uri(acces.serveur().resolve("/api/v1/verifications"))
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("sha256", empreinte.hex(), "cms", sceau.signature().orElse("")))
                .retrieve().body(JsonNode.class));
        Optional<JsonNode> premiere = StreamSupport.stream(rapport.path("signatures").spliterator(), false).findFirst();
        boolean toutesValides = StreamSupport.stream(rapport.path("signatures").spliterator(), false)
                .allMatch(une -> une.path("valide").asBoolean());
        return new VerificationDuSceau(rapport.path("integre").asBoolean() && premiere.isPresent() && toutesValides,
                premiere.map(une -> une.path("signataire").asString(null)),
                premiere.map(une -> une.path("horodatage").asString(null)).map(Instant::parse),
                Optional.ofNullable(rapport.path("niveau").asString(null)));
    }

    private JsonNode appeler(Supplier<JsonNode> appel) {
        try {
            JsonNode reponse = appel.get();
            if (reponse == null) {
                throw new SignatureElectroniqueIndisponible("VinaSign n'a rien répondu.");
            }
            return reponse;
        } catch (HttpClientErrorException.Unauthorized jetonRefuse) {
            jetons.oublier();
            throw new SignatureElectroniqueIndisponible("VinaSign a refusé le jeton de Télésoin; réessayez.", jetonRefuse);
        } catch (RestClientException panne) {
            throw new SignatureElectroniqueIndisponible("VinaSign ne répond pas; réessayez dans un moment.", panne);
        }
    }
}
