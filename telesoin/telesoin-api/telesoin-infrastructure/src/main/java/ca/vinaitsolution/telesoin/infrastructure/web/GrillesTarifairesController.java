package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.facturation.ImporterLesGrillesTarifaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Grilles tarifaires des prestataires : essai à blanc, mise en vigueur, versions (critère 9.1, US-469). */
@RestController
@RequestMapping("/api/facturation/partenaires/{partenaire}/grilles")
public class GrillesTarifairesController {

    /** Une grille de 1 Mio au plus : quelques milliers de tarifs. */
    static final int TAILLE_MAXIMALE = 1_048_576;

    private final ImporterLesGrillesTarifaires importer;
    private final FournisseurContexte fournisseurContexte;

    public GrillesTarifairesController(ImporterLesGrillesTarifaires importer, FournisseurContexte fournisseurContexte) {
        this.importer = importer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le fichier CSV, et le motif de la mise en vigueur. */
    public record Demande(@NotBlank @Size(max = TAILLE_MAXIMALE) String contenu, @Size(max = 300) String motif) {

        ImporterLesGrillesTarifaires.Fichier fichier() {
            return new ImporterLesGrillesTarifaires.Fichier(contenu, motif);
        }
    }

    @GetMapping
    public List<ImporterLesGrillesTarifaires.VueGrille> versions(HttpServletRequest requete,
                                                                 @PathVariable UUID partenaire) {
        return importer.versions(fournisseurContexte.depuis(requete), partenaire);
    }

    @PostMapping("/essai")
    public ImporterLesGrillesTarifaires.VueEssai essayer(HttpServletRequest requete, @PathVariable UUID partenaire,
                                                         @Valid @RequestBody Demande demande) {
        return importer.essayer(fournisseurContexte.depuis(requete), partenaire, demande.fichier());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ImporterLesGrillesTarifaires.VueGrille mettreEnVigueur(HttpServletRequest requete,
                                                                 @PathVariable UUID partenaire,
                                                                 @Valid @RequestBody Demande demande) {
        return importer.mettreEnVigueur(fournisseurContexte.depuis(requete), partenaire, demande.fichier());
    }
}
