package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauDUnAutreFournisseur;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Clock;
import java.util.Map;
import java.util.Optional;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * VinaSign Time (VS-165, US-653, ADR-0273) : la signature reste celle de Télésoin, et l'autorité d'horodatage atteste
 * l'instant. Seule l'empreinte SHA-256 part; le jeton RFC 3161 rendu est lui-même un CMS signé, conservé comme la
 * signature du sceau. Il est vérifié avant d'être conservé, puis à la demande, sans appel réseau.
 */
public final class HorodatageVinaSignTime implements ServiceDeSignatureElectronique {

    public static final String FOURNISSEUR = "vinasign-time";
    /** La portée qu'exige l'horodatage d'une empreinte. */
    public static final String PORTEE = "horodatage";

    private final AccesVinaSign acces;
    private final JetonsVinaSign jetons;
    private final AncresDHorodatage ancres;
    private final RestClient client;
    private final Clock horloge;

    public HorodatageVinaSignTime(AccesVinaSign acces, JetonsVinaSign jetons, AncresDHorodatage ancres,
                                  RestClient client, Clock horloge) {
        this.acces = acces;
        this.jetons = jetons;
        this.ancres = ancres;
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
        String jeton = demander(empreinte);
        if (!attester(empreinte, jeton).valide()) {
            throw new SignatureElectroniqueIndisponible("VinaSign Time a rendu un jeton que Télésoin ne reconnaît pas : "
                    + "autre empreinte, ou autorité non déclarée.");
        }
        return new SceauElectronique(FOURNISSEUR, empreinte, Optional.of(jeton), true, horloge.instant());
    }

    @Override
    public VerificationDuSceau verifier(EmpreinteDuContenu empreinte, SceauElectronique sceau) {
        if (!sceau.estDe(FOURNISSEUR)) {
            throw new SceauDUnAutreFournisseur(sceau, FOURNISSEUR);
        }
        return attester(empreinte, sceau.signature().orElse(""));
    }

    private VerificationDuSceau attester(EmpreinteDuContenu empreinte, String base64) {
        Optional<JetonRfc3161> jeton = JetonRfc3161.lire(base64);
        Optional<String> autorite = jeton.flatMap(lu -> lu.autorite(ancres.certificats()));
        // Une heure qu'aucune autorité déclarée n'atteste n'est pas montrée.
        return new VerificationDuSceau(autorite.isPresent() && jeton.orElseThrow().porteSur(empreinte), autorite,
                autorite.flatMap(connue -> jeton.map(JetonRfc3161::instant)),
                autorite.map(connue -> JetonRfc3161.NIVEAU));
    }

    private String demander(EmpreinteDuContenu empreinte) {
        try {
            JsonNode reponse = client.post().uri(acces.serveur().resolve("/api/v1/timestamps"))
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jetons.jeton())
                    .contentType(MediaType.APPLICATION_JSON).body(Map.of("sha256", empreinte.hex()))
                    .retrieve().body(JsonNode.class);
            return Optional.ofNullable(reponse).map(corps -> corps.path("jeton").asText())
                    .filter(jeton -> !jeton.isEmpty()).orElseThrow(() -> new SignatureElectroniqueIndisponible(
                            "VinaSign Time n'a rendu aucun jeton d'horodatage."));
        } catch (HttpClientErrorException.Unauthorized jetonRefuse) {
            jetons.oublier();
            throw new SignatureElectroniqueIndisponible("VinaSign Time a refusé le jeton de Télésoin; réessayez.",
                    jetonRefuse);
        } catch (RestClientException panne) {
            throw new SignatureElectroniqueIndisponible("VinaSign Time ne répond pas; réessayez dans un moment.", panne);
        }
    }
}
