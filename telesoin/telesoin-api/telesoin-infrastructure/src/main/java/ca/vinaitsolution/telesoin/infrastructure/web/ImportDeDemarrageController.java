package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.demarrage.ImporterLesDonneesDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.DepotRapportsDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.FichierDeDemarrage;
import ca.vinaitsolution.telesoin.domain.demarrage.RapportDeDemarrage;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Importation initiale des dossiers de démarrage (critère 19.13, ADR-0128) : format et gabarit, simulation, exécution,
 * rapports consultables et téléchargeables.
 *
 * <p>Le fichier est un CSV lu comme l'échange des référentiels (DYN-03) : séparateur deviné, guillemets RFC 4180,
 * apostrophe anti-formule retirée; décodé comme l'import du registre (UTF-8, puis Latin-1).
 */
@RestController
@RequestMapping("/api/administration/import-de-demarrage")
public class ImportDeDemarrageController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);
    /** L'indicateur d'ordre UTF-8 fait lire les accents correctement par les tableurs. */
    private static final String INDICATEUR_UTF8 = "﻿";
    /** 5 000 lignes d'identité et de suivi tiennent en moins d'un mégaoctet. */
    private static final int OCTETS_MAXIMUM = 4 * 1024 * 1024;

    private final ImporterLesDonneesDeDemarrage importer;
    private final FournisseurContexte fournisseurContexte;

    public ImportDeDemarrageController(ImporterLesDonneesDeDemarrage importer,
                                       FournisseurContexte fournisseurContexte) {
        this.importer = importer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Une ligne du rapport, la fiche désignée par son identifiant. */
    public record VueLigne(int numero, String issue, String suivi, String usager, String raison, List<String> ecarts) {
    }

    public record VueRapport(String identifiant, String auteur, Instant le, String nomFichier, String empreinte,
                             boolean simulation, RapportDeDemarrage.Comptes comptes, List<VueLigne> lignes) {
    }

    public record VueResume(String identifiant, String auteur, Instant le, String nomFichier, String empreinte,
                            RapportDeDemarrage.Comptes comptes) {
    }

    @GetMapping("/format")
    public ImporterLesDonneesDeDemarrage.VueFormat format(HttpServletRequest requete) {
        return importer.format(fournisseurContexte.depuis(requete));
    }

    /** Le gabarit à remplir : l'en-tête documenté, et une ligne d'exemple. */
    @GetMapping("/gabarit")
    public ResponseEntity<String> gabarit(HttpServletRequest requete) {
        ImporterLesDonneesDeDemarrage.VueFormat format = importer.format(fournisseurContexte.depuis(requete));
        return telechargement("gabarit-import-de-demarrage.csv",
                CsvSimple.ligne(format.entete()) + CsvSimple.ligne(format.exemple()));
    }

    @PostMapping("/simulation")
    public VueRapport simuler(HttpServletRequest requete, @RequestParam("fichier") MultipartFile fichier) {
        return vue(importer.simuler(fournisseurContexte.depuis(requete), lire(fichier)));
    }

    @PostMapping("/execution")
    public VueRapport executer(HttpServletRequest requete, @RequestParam("fichier") MultipartFile fichier) {
        return vue(importer.executer(fournisseurContexte.depuis(requete), lire(fichier)));
    }

    @GetMapping("/rapports")
    public List<VueResume> rapports(HttpServletRequest requete) {
        return importer.rapports(fournisseurContexte.depuis(requete)).stream().map(ImportDeDemarrageController::vue)
                .toList();
    }

    @GetMapping("/rapports/{identifiant}")
    public VueRapport rapport(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return vue(importer.rapport(fournisseurContexte.depuis(requete), identifiant));
    }

    /** Le rapport en CSV : une ligne par ligne du fichier, avec son issue et sa raison. */
    @GetMapping("/rapports/{identifiant}/csv")
    public ResponseEntity<String> telecharger(HttpServletRequest requete, @PathVariable UUID identifiant) {
        RapportDeDemarrage rapport = importer.rapport(fournisseurContexte.depuis(requete), identifiant);
        StringBuilder csv = new StringBuilder(CsvSimple.ligne(List.of("ligne", "issue", "suivi", "usager", "raison",
                "ecarts")));
        for (RapportDeDemarrage.Ligne ligne : rapport.lignes()) {
            csv.append(CsvSimple.ligne(List.of(String.valueOf(ligne.numero()), ligne.issue().name(),
                    ligne.suivi().name(), ligne.usager() == null ? "" : ligne.usager().toString(),
                    ligne.raison() == null ? "" : ligne.raison(), String.join(" ", ligne.ecarts()))));
        }
        return telechargement("rapport-import-de-demarrage-" + identifiant + ".csv", csv.toString());
    }

    private static ResponseEntity<String> telechargement(String nom, String contenu) {
        return ResponseEntity.ok().contentType(CSV)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + nom + "\"")
                .body(INDICATEUR_UTF8 + contenu);
    }

    private static FichierDeDemarrage lire(MultipartFile fichier) {
        if (fichier.isEmpty()) {
            throw new RegleMetierViolee("refus.web.demarrage.fichier-vide", "Le fichier reçu est vide.");
        }
        if (fichier.getSize() > OCTETS_MAXIMUM) {
            throw new RegleMetierViolee("refus.web.demarrage.fichier-trop-lourd",
                    "Le fichier dépasse 4 Mo : découpez la reprise en lots.");
        }
        byte[] octets;
        try {
            octets = fichier.getBytes();
        } catch (IOException illisible) {
            throw new RegleMetierViolee("refus.web.demarrage.fichier-illisible",
                    "Le fichier n'a pas pu être lu. Réessayez.");
        }
        List<FichierDeDemarrage.Ligne> lignes = CsvDesReferentiels.lire(RegistreUsagersController.decoder(octets))
                .stream().map(ligne -> new FichierDeDemarrage.Ligne(ligne.numero(), nommees(ligne.champs()))).toList();
        return new FichierDeDemarrage(String.valueOf(fichier.getOriginalFilename()), empreinte(octets), lignes);
    }

    /** Une colonne sans nom — le séparateur final qu'ajoute un tableur — ne porte rien : elle est ignorée. */
    private static Map<String, String> nommees(Map<String, String> champs) {
        Map<String, String> nommees = new LinkedHashMap<>();
        champs.forEach((nom, valeur) -> {
            if (!nom.isBlank()) {
                nommees.put(nom, valeur);
            }
        });
        return nommees;
    }

    static String empreinte(byte[] octets) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(octets));
        } catch (NoSuchAlgorithmException absent) {
            // SHA-256 est exigé de toute plateforme Java (JCA) : son absence est une installation défaite.
            throw new IllegalStateException(absent);
        }
    }

    private static VueRapport vue(RapportDeDemarrage rapport) {
        return new VueRapport(rapport.identifiant().toString(), rapport.auteur(), rapport.le(), rapport.nomFichier(),
                rapport.empreinte(), rapport.simulation(), rapport.comptes(), rapport.lignes().stream()
                .map(ligne -> new VueLigne(ligne.numero(), ligne.issue().name(), ligne.suivi().name(),
                        ligne.usager() == null ? null : ligne.usager().toString(), ligne.raison(), ligne.ecarts()))
                .toList());
    }

    private static VueResume vue(DepotRapportsDeDemarrage.Resume resume) {
        return new VueResume(resume.identifiant().toString(), resume.auteur(), resume.le(), resume.nomFichier(),
                resume.empreinte(), resume.comptes());
    }
}
