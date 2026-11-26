package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.chronologie.DossierProduit;
import ca.vinaitsolution.telesoin.application.chronologie.ExporterLeDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.FormatDuDossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.PaquetDuDossier;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.UUID;
import org.springframework.core.io.AbstractResource;
import org.springframework.core.io.Resource;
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
 *
 * <p>Elle est remise <strong>en flux</strong> depuis le fichier temporaire chiffré du producteur, puis libérée
 * (ADR-0130) : la taille d'un dossier complet, pièces jointes comprises, ne passe jamais par la mémoire.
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
    @Operation(summary = "Export complet du dossier d'un usager",
            description = "Le dossier entier, selon les droits de chaque rubrique : archive ZIP (format ARCHIVE, par "
                    + "défaut — dossier.pdf PDF/A-2b, un JSON par rubrique, rubriques/pieces_jointes.json, chaque pièce "
                    + "jointe versée sous pieces-jointes/<identifiant>-<nom>, manifeste.json avec l'empreinte SHA-256 "
                    + "de chaque fichier, sceau) ou Bundle FHIR R4 de type document (format FHIR_R4 — pièces en "
                    + "DocumentReference, contenu en attachment.data). Aucun volet tronqué; une pièce retirée est "
                    + "décrite sans son contenu; ce que la personne ne peut pas lire est exclu et dit. Empreinte "
                    + "SHA-256 de l'archive en en-tête X-Telesoin-Empreinte-Sha256. Permission usager.dossier.exporter "
                    + "(403 sinon), usager de l'établissement (404 sinon), format inconnu (400); journalisé.")
    public ResponseEntity<Resource> exporter(HttpServletRequest requete, @PathVariable UUID identifiant,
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
                .contentLength(paquet.taille())
                .body(new Remise(paquet));
    }

    /**
     * L'archive lue une fois, puis libérée à la fermeture du flux — que la remise aille au bout ou que la personne
     * l'interrompe : le convertisseur de Spring ferme toujours le flux qu'il a ouvert.
     */
    static final class Remise extends AbstractResource {

        private final PaquetDuDossier paquet;

        Remise(PaquetDuDossier paquet) {
            this.paquet = paquet;
        }

        @Override
        public String getDescription() {
            return "Archive du dossier " + paquet.nomDeFichier();
        }

        @Override
        public String getFilename() {
            return paquet.nomDeFichier();
        }

        @Override
        public long contentLength() {
            return paquet.taille();
        }

        @Override
        public InputStream getInputStream() throws IOException {
            return new FilterInputStream(paquet.ouvrir()) {
                @Override
                public void close() throws IOException {
                    try {
                        super.close();
                    } finally {
                        paquet.liberer();
                    }
                }
            };
        }
    }
}
