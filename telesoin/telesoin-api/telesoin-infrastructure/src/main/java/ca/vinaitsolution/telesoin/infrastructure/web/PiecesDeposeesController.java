package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepot;
import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepotsDuMandat;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Les pièces déposées par les partenaires, en quarantaine (critère 8.4; ADR-0089) : déposées au portail, examinées,
 * acceptées ou refusées par l'équipe qui suit le mandat. Le contenu en quarantaine part en pièce jointe, jamais
 * affiché en ligne, et sans être mis en cache.
 */
@RestController
public class PiecesDeposeesController {

    private final PiecesDeposeesParLesPartenaires depots;
    private final FournisseurContexte fournisseurContexte;

    public PiecesDeposeesController(PiecesDeposeesParLesPartenaires depots, FournisseurContexte fournisseurContexte) {
        this.depots = depots;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La catégorie de pièce jointe où verser la pièce au dossier. */
    public record DemandeAcceptation(UUID categorie) {
    }

    /** Le motif du refus, que le partenaire lira. */
    public record DemandeRefus(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping("/api/portail-partenaire/pieces-deposees")
    public List<VueDepot> mesDepots(HttpServletRequest requete) {
        return depots.mesDepots(fournisseurContexte.depuis(requete));
    }

    @PostMapping(path = "/api/portail-partenaire/mandats/{mandat}/pieces-deposees",
            consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public List<VueDepot> deposer(HttpServletRequest requete, @PathVariable String mandat,
                                  @RequestParam("titre") String titre, @RequestParam("fichier") MultipartFile fichier) {
        if (fichier == null || fichier.isEmpty()) {
            throw new RegleMetierViolee("refus.infrastructure.web.aucun-fichier-recu", "Aucun fichier reçu.");
        }
        byte[] contenu;
        try {
            contenu = fichier.getBytes();
        } catch (IOException illisible) {
            throw new RegleMetierViolee("refus.infrastructure.web.fichier-pu-etre-lu-reessayez",
                    "Le fichier n'a pas pu être lu. Réessayez.");
        }
        return depots.deposer(fournisseurContexte.depuis(requete), mandat,
                new PiecesDeposeesParLesPartenaires.CommandeDepot(titre, fichier.getOriginalFilename(),
                        fichier.getContentType(), contenu));
    }

    @GetMapping("/api/mandats-partenaires/{mandat}/pieces-deposees")
    public VueDepotsDuMandat duMandat(HttpServletRequest requete, @PathVariable String mandat) {
        return depots.duMandat(fournisseurContexte.depuis(requete), mandat);
    }

    @GetMapping("/api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/contenu")
    public ResponseEntity<byte[]> telecharger(HttpServletRequest requete, @PathVariable String mandat,
                                              @PathVariable String depot) {
        PiecesPourLesPartenaires.Contenu contenu = depots.telecharger(fournisseurContexte.depuis(requete), mandat,
                depot);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contenu.typeDuContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(contenu.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(contenu.octets());
    }

    @PostMapping("/api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/acceptation")
    public PiecesDeposeesParLesPartenaires.VueAcceptation accepter(HttpServletRequest requete,
                                                                   @PathVariable String mandat,
                                                                   @PathVariable String depot,
                                                                   @RequestBody DemandeAcceptation demande) {
        return depots.accepter(fournisseurContexte.depuis(requete), mandat, depot, demande.categorie());
    }

    @PostMapping("/api/mandats-partenaires/{mandat}/pieces-deposees/{depot}/refus")
    public VueDepotsDuMandat refuser(HttpServletRequest requete, @PathVariable String mandat,
                                     @PathVariable String depot, @Valid @RequestBody DemandeRefus demande) {
        return depots.refuser(fournisseurContexte.depuis(requete), mandat, depot, demande.motif());
    }
}
