package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.chronologie.DossierProduit;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Export complet du dossier d'un usager (critère 3.8 du Devis, ADR-0054) : une archive ZIP — document
 * lisible, contenu structuré par rubrique, manifeste —, ou, sur {@code ?format=FHIR_R4}, un Bundle FHIR R4 de type
 * {@code document} en JSON (critère 22.2, ADR-0088). Sans format, l'archive : l'adresse garde son sens d'origine.
 * Un format inconnu est refusé (400).
 *
 * <p>L'archive est entièrement produite avant le premier octet : un refus (403), un usager d'un autre
 * établissement (404) ou une panne restent des réponses d'erreur lisibles. L'empreinte SHA-256 de l'archive
 * accompagne la réponse, pour que l'écran la montre et que la personne puisse la noter.
 */
@RestController
public class ExportDuDossierController {

    static final String EMPREINTE = "X-Telesoin-Empreinte-Sha256";

    private final ExporterLeDossier exporter;
    private final FournisseurContexte fournisseurContexte;

    public ExportDuDossierController(ExporterLeDossier exporter, FournisseurContexte fournisseurContexte) {
        this.exporter = exporter;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/registre-usagers/{identifiant}/dossier/export")
    public ResponseEntity<byte[]> exporter(HttpServletRequest requete, @PathVariable UUID identifiant,
                                           @RequestParam(defaultValue = "ARCHIVE") FormatDuDossierExporte format) {
        DossierProduit produit = exporter.exporter(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiant), format);
        PaquetDuDossier paquet = produit.paquet();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(produit.format().typeDeMedia()))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(paquet.nomDeFichier()).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header(EMPREINTE, paquet.empreinte())
                .body(paquet.octets());
    }
}
