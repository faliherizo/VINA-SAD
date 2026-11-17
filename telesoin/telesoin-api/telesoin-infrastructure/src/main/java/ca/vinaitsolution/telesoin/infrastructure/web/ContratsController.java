package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.tenant.GererLesContrats;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** DYN-SA-01, DYN-SA-08 — contrat d'un établissement, tenu par l'exploitation. */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/contrat")
public class ContratsController {

    private final GererLesContrats gerer;
    private final FournisseurContexte fournisseurContexte;

    public ContratsController(GererLesContrats gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public GererLesContrats.VueContrat consulter(HttpServletRequest requete, @PathVariable String code) {
        return gerer.consulter(fournisseurContexte.depuis(requete), code);
    }

    @PutMapping
    public GererLesContrats.VueContrat definir(HttpServletRequest requete, @PathVariable String code,
                                               @RequestBody GererLesContrats.Saisie saisie) {
        return gerer.definir(fournisseurContexte.depuis(requete), code, saisie);
    }

    @PostMapping("/option")
    public GererLesContrats.VueContrat exercerUneOption(HttpServletRequest requete, @PathVariable String code) {
        return gerer.exercerUneOption(fournisseurContexte.depuis(requete), code);
    }
}
