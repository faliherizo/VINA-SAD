package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

/** Un relevé exporté, servi en pièce jointe (US-630) : jamais mis en cache, il porte des montants à facturer. */
final class ReponseDeReleve {

    private ReponseDeReleve() {
    }

    static ResponseEntity<byte[]> de(DocumentExporte document) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(document.typeDeContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"%s\""
                        .formatted(document.nomDeFichier()))
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(document.contenu());
    }
}
