package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.signature.RecevoirLesEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EnveloppeDeSignature;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.HorsCloisonnement;
import ca.vinaitsolution.telesoin.infrastructure.cloisonnement.MotifDeContournement;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.EvenementsVinaSign;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.SignatureElectroniqueVinaSign;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import java.time.Clock;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les webhooks de VinaSign (VS-091, ADR-0126) : {@code signer.signed}, {@code signer.declined}, {@code envelope.expired},
 * {@code envelope.cancelled}… Chacun n'est reçu que signé HMAC-SHA256 par un secret actif, daté de moins de cinq
 * minutes; le corps ne porte que des identifiants. Un même événement livré deux fois n'est traité qu'une fois; tout
 * événement authentique répond 204, qu'il désigne ou non une signature de Télésoin — VinaSign cesse ainsi de le livrer.
 */
@RestController
public class EvenementsVinaSignController {

    private static final ObjectMapper JSON = JsonMapper.builderWithJackson2Defaults().build();

    private final RecevoirLesEvenementsDeSignature recevoir;
    private final ObjectProvider<EvenementsVinaSign> verification;
    private final Clock horloge;

    public EvenementsVinaSignController(RecevoirLesEvenementsDeSignature recevoir,
                                        ObjectProvider<EvenementsVinaSign> verification, Clock horloge) {
        this.recevoir = recevoir;
        this.verification = verification;
        this.horloge = horloge;
    }

    @PostMapping("/api/integrations/vinasign/evenements")
    @HorsCloisonnement(MotifDeContournement.FOURNISSEUR_DE_SIGNATURE)
    public ResponseEntity<Void> recevoir(@RequestHeader(value = "VinaSign-Signature", required = false) String signature,
                                         @RequestBody byte[] corps) {
        EvenementsVinaSign evenements = verification.getIfAvailable();
        if (evenements == null) {
            return ResponseEntity.notFound().build();
        }
        if (!evenements.authentique(signature, corps)) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).build();
        }
        JsonNode lu = lire(corps);
        String type = lu.path("type").asString();
        recevoir.recevoir(new EvenementDeSignatureRecu(SignatureElectroniqueVinaSign.FOURNISSEUR,
                lu.path("id").asString(), type, new EnveloppeDeSignature(lu.path("data").path("envelopeId").asString()),
                EvenementsVinaSign.statut(type), horloge.instant()));
        return ResponseEntity.noContent().build();
    }

    private static JsonNode lire(byte[] corps) {
        try {
            return JSON.readTree(corps);
        } catch (JacksonException illisible) {
            throw new RegleMetierViolee("refus.web.signature.evenement-illisible",
                    "Corps d'événement illisible : JSON attendu.");
        }
    }
}
