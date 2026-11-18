package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.referentiel.EchangerLesReferentiels;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Export et import CSV d'un référentiel (DYN-03). L'import répond toujours par son rapport, même
 * refusé : c'est lui qui dit quelle ligne corriger.
 */
@RestController
@RequestMapping("/api/administration/referentiels/{type}")
public class EchangeDesReferentielsController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private final EchangerLesReferentiels echanger;
    private final FournisseurContexte fournisseurContexte;

    public EchangeDesReferentielsController(EchangerLesReferentiels echanger, FournisseurContexte fournisseurContexte) {
        this.echanger = echanger;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/export")
    public ResponseEntity<String> exporter(HttpServletRequest requete, @PathVariable String type) {
        String csv = CsvDesReferentiels.ecrire(echanger.exporter(fournisseurContexte.depuis(requete), type));
        return ResponseEntity.ok()
                .contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"referentiel-" + type + ".csv\"")
                // L'indicateur d'ordre UTF-8 fait lire les accents correctement par les tableurs.
                .body("﻿" + csv);
    }

    @PostMapping(path = "/import", consumes = {"text/csv", MediaType.TEXT_PLAIN_VALUE})
    public EchangerLesReferentiels.Rapport importer(HttpServletRequest requete, @PathVariable String type,
                                                    @RequestParam(defaultValue = "false") boolean simulation,
                                                    @RequestBody String contenu) {
        return echanger.importer(fournisseurContexte.depuis(requete), type, CsvDesReferentiels.lire(contenu),
                simulation);
    }
}
