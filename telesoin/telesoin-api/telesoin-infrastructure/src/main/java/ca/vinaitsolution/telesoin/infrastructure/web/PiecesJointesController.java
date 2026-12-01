package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.piecejointe.JoindreAuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Pièces jointes au dossier d'un usager (critère 3.7, ADR-0061) : dépôt, liste, téléchargement et retrait. Le
 * contenu téléchargé part en pièce jointe, jamais affiché en ligne, et sans être mis en cache.
 */
@RestController
@RequestMapping("/api/dossier-sante/usagers/{usager}/pieces-jointes")
public class PiecesJointesController {

    private final JoindreAuDossier pieces;
    private final FournisseurContexte fournisseurContexte;

    public PiecesJointesController(JoindreAuDossier pieces, FournisseurContexte fournisseurContexte) {
        this.pieces = pieces;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeRetrait(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping
    public List<JoindreAuDossier.VuePiece> lister(HttpServletRequest requete, @PathVariable UUID usager) {
        return pieces.pieces(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager));
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public JoindreAuDossier.VuePiece deposer(HttpServletRequest requete, @PathVariable UUID usager,
                                            @RequestParam("categorie") UUID categorie,
                                            @RequestParam("titre") String titre,
                                            @RequestParam("fichier") MultipartFile fichier) {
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
        return pieces.deposer(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager),
                new JoindreAuDossier.Depot(categorie, titre, fichier.getOriginalFilename(), contenu));
    }

    @GetMapping("/{piece}/contenu")
    public ResponseEntity<byte[]> telecharger(HttpServletRequest requete, @PathVariable UUID usager,
                                              @PathVariable UUID piece) {
        JoindreAuDossier.Contenu contenu = pieces.telecharger(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(usager), piece);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contenu.typeDuContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(contenu.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(contenu.octets());
    }

    @PostMapping("/{piece}/retrait")
    public JoindreAuDossier.VuePiece retirer(HttpServletRequest requete, @PathVariable UUID usager,
                                            @PathVariable UUID piece, @Valid @RequestBody DemandeRetrait demande) {
        return pieces.retirer(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), piece,
                demande.motif());
    }
}
