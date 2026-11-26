package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil;
import ca.vinaitsolution.telesoin.application.libelle.ChoisirLaLangueDuProfil.VueLangueDuProfil;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Critère 1.2 (ADR-0120) — la langue de l'interface retenue au profil de la personne connectée, et d'elle
 * seule : l'identité vient de la session, jamais de la demande.
 */
@RestController
@RequestMapping("/api/mon-compte/langue")
public class LangueDuProfilController {

    private final ChoisirLaLangueDuProfil choisir;
    private final FournisseurContexte fournisseurContexte;

    public LangueDuProfilController(ChoisirLaLangueDuProfil choisir, FournisseurContexte fournisseurContexte) {
        this.choisir = choisir;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** La langue choisie, par son code ({@code fr}, {@code en}). */
    public record DemandeDeLangue(String langue) {
    }

    @GetMapping
    public VueLangueDuProfil lire(HttpServletRequest requete) {
        return choisir.lire(fournisseurContexte.depuis(requete));
    }

    @PutMapping
    public VueLangueDuProfil choisir(HttpServletRequest requete, @RequestBody DemandeDeLangue demande) {
        return choisir.choisir(fournisseurContexte.depuis(requete), demande == null ? null : demande.langue());
    }
}
