package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.donnees.ConsulterLesDestructions;
import ca.vinaitsolution.telesoin.application.donnees.DemandeDInstruction;
import ca.vinaitsolution.telesoin.application.donnees.DetruireLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.VueInstructionDeDestruction;
import ca.vinaitsolution.telesoin.domain.donnees.AttestationDeDestruction;
import ca.vinaitsolution.telesoin.infrastructure.donnees.AttestationEnPdf;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S06, FONC-S07 (Contrat 10.23.06) — instructions de destruction, exécution, journal
 * d'effacement et attestation.
 *
 * <p>L'exploitation consigne et exécute sous {@code /api/exploitation} (réservé au super-administrateur
 * par la sécurité, et par chaque cas d'utilisation); l'établissement consulte sous
 * {@code /api/destructions}, la permission décidant dans le cas d'utilisation.
 */
@RestController
public class DestructionsController {

    private static final String DE_L_ETABLISSEMENT = "/api/exploitation/etablissements/{code}/destructions";

    private final DetruireLesDonnees detruire;
    private final ConsulterLesDestructions consulter;
    private final FournisseurContexte contexte;

    public DestructionsController(DetruireLesDonnees detruire, ConsulterLesDestructions consulter,
                                  FournisseurContexte contexte) {
        this.detruire = detruire;
        this.consulter = consulter;
        this.contexte = contexte;
    }

    @GetMapping("/api/exploitation/destructions")
    public List<VueInstructionDeDestruction> toutes(HttpServletRequest requete) {
        return detruire.lister(contexte.depuis(requete));
    }

    @PostMapping(DE_L_ETABLISSEMENT)
    @ResponseStatus(HttpStatus.CREATED)
    public VueInstructionDeDestruction consigner(HttpServletRequest requete, @PathVariable String code,
                                                 @RequestBody DemandeDInstruction demande) {
        return detruire.consigner(contexte.depuis(requete), code, demande);
    }

    @PostMapping(DE_L_ETABLISSEMENT + "/{instruction}/execution")
    public VueInstructionDeDestruction executer(HttpServletRequest requete, @PathVariable String code,
                                                @PathVariable UUID instruction) {
        return detruire.executer(contexte.depuis(requete), code, instruction);
    }

    @GetMapping(DE_L_ETABLISSEMENT + "/{instruction}/attestation")
    public ResponseEntity<byte[]> attestationPourLExploitation(HttpServletRequest requete, @PathVariable String code,
                                                               @PathVariable UUID instruction) {
        return pdf(detruire.attestation(contexte.depuis(requete), code, instruction), instruction);
    }

    @GetMapping("/api/destructions")
    public List<VueInstructionDeDestruction> pourLEtablissement(HttpServletRequest requete) {
        return consulter.lister(contexte.depuis(requete));
    }

    @GetMapping("/api/destructions/{instruction}/attestation")
    public ResponseEntity<byte[]> attestationPourLEtablissement(HttpServletRequest requete,
                                                                @PathVariable UUID instruction) {
        return pdf(consulter.attestation(contexte.depuis(requete), instruction), instruction);
    }

    private static ResponseEntity<byte[]> pdf(AttestationDeDestruction attestation, UUID instruction) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"attestation-destruction-%s.pdf\""
                        .formatted(instruction))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(AttestationEnPdf.rendre(attestation));
    }
}
