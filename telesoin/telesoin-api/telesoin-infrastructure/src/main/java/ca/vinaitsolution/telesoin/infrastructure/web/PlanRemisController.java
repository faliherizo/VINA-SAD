package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plan.RemettreLePlanALUsager;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Le plan d'intervention remis à l'usager (addenda 1, Q19; ADR-0179) : un PDF/A-2b, qui se lit à l'écran et
 * s'imprime tel quel. La remise est journalisée, l'usager nommé; le nom du fichier ne nomme pas l'usager.
 */
@RestController
@Validated
@RequestMapping("/api/plans-d-intervention")
public class PlanRemisController {

    private final RemettreLePlanALUsager remettre;
    private final FournisseurContexte fournisseurContexte;

    public PlanRemisController(RemettreLePlanALUsager remettre, FournisseurContexte fournisseurContexte) {
        this.remettre = remettre;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * @param version le numéro de la version à remettre; sans lui, la version en vigueur
     * @param langue  la langue du document ({@code fr}, {@code en}…); sans elle, le français
     */
    @GetMapping("/usagers/{usager}/{plan}/remise")
    public ResponseEntity<byte[]> remettre(HttpServletRequest requete, @PathVariable UUID usager,
                                           @PathVariable UUID plan, @RequestParam(required = false) @Min(1)
                                           Integer version, @RequestParam(required = false)
                                           @Pattern(regexp = "[a-zA-Z]{2}(-[a-zA-Z]{2})?") String langue) {
        RemettreLePlanALUsager.PlanRemis remis = remettre.remettre(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(usager), plan, new RemettreLePlanALUsager.Demande(version, langue));
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(remis.document().typeDeContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(remis.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(remis.document().contenu());
    }
}
