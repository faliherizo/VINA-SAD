package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;

/**
 * En-têtes de la réponse qui porte une archive de données, selon sa forme annoncée (ADR-0083) : un ZIP en clair,
 * ou un message OpenPGP binaire nommé {@code .zip.gpg} — l'extension que GnuPG retire au déchiffrement.
 */
final class ReponseDArchive {

    private ReponseDArchive() {
    }

    static void preparer(HttpServletResponse reponse, FormeDeLArchive forme, String nomSansExtension) {
        reponse.setContentType(forme.estChiffree() ? "application/octet-stream" : "application/zip");
        reponse.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"%s.%s\""
                .formatted(nomSansExtension, forme.estChiffree() ? "zip.gpg" : "zip"));
        reponse.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
    }
}
