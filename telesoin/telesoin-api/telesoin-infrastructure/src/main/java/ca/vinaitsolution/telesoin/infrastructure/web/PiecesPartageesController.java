package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPieces;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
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
 * Les pièces jointes ouvertes aux partenaires (critères 8.2 et 8.4; ADR-0080) : l'équipe les ouvre et les retire sur
 * un mandat, le partenaire les lit et les télécharge depuis son portail.
 */
@RestController
public class PiecesPartageesController {

    private final PartagerLesPieces partager;
    private final FournisseurContexte fournisseurContexte;

    public PiecesPartageesController(PartagerLesPieces partager, FournisseurContexte fournisseurContexte) {
        this.partager = partager;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La pièce du dossier à ouvrir au partenaire. */
    public record DemandePartage(@NotNull UUID piece) {
    }

    /** Le motif du retrait d'un partage. */
    public record DemandeRetraitDuPartage(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping("/api/mandats-partenaires/{mandat}/pieces")
    public PartagerLesPieces.VuePartagesDuMandat duMandat(HttpServletRequest requete, @PathVariable String mandat) {
        return partager.duMandat(fournisseurContexte.depuis(requete), mandat);
    }

    @PostMapping("/api/mandats-partenaires/{mandat}/pieces")
    @ResponseStatus(HttpStatus.CREATED)
    public PartagerLesPieces.VuePartagesDuMandat partager(HttpServletRequest requete, @PathVariable String mandat,
                                                         @Valid @RequestBody DemandePartage demande) {
        return partager.partager(fournisseurContexte.depuis(requete), mandat, demande.piece());
    }

    @PostMapping("/api/mandats-partenaires/{mandat}/pieces/{partage}/retrait")
    public PartagerLesPieces.VuePartagesDuMandat retirer(HttpServletRequest requete, @PathVariable String mandat,
                                                        @PathVariable String partage,
                                                        @Valid @RequestBody DemandeRetraitDuPartage demande) {
        return partager.retirer(fournisseurContexte.depuis(requete), mandat, partage, demande.motif());
    }

    @GetMapping("/api/portail-partenaire/pieces")
    public List<PartagerLesPieces.VuePartage> auPortail(HttpServletRequest requete) {
        return partager.auPortail(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/api/portail-partenaire/pieces/{partage}/contenu")
    public ResponseEntity<byte[]> telecharger(HttpServletRequest requete, @PathVariable String partage) {
        PiecesPourLesPartenaires.Contenu contenu = partager.telecharger(fournisseurContexte.depuis(requete), partage);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contenu.typeDuContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(contenu.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(contenu.octets());
    }
}
