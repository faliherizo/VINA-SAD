package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConsulterSesAvis;
import ca.vinaitsolution.telesoin.infrastructure.securite.EtablirLaSessionHttp;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les avis du compte de la session (US-647, ADR-0244) : ce qu'une fusion de dossiers a changé à son accès. Le compte
 * est lu dans la session, jamais dans la requête; sans session ouverte par une connexion, il n'y a aucun avis.
 */
@RestController
@RequestMapping("/api/mes-avis-de-compte")
public class AvisDuCompteController {

    private final ConsulterSesAvis avis;
    private final FournisseurContexte fournisseurContexte;

    public AvisDuCompteController(ConsulterSesAvis avis, FournisseurContexte fournisseurContexte) {
        this.avis = avis;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public List<ConsulterSesAvis.VueAvisAuCompte> avisNonLus(HttpServletRequest requete) {
        return avis.nonLus(fournisseurContexte.depuis(requete), compte(requete));
    }

    @PostMapping("/{avis}/lu")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void avisLu(HttpServletRequest requete, @PathVariable("avis") UUID identifiant) {
        avis.prendreConnaissance(fournisseurContexte.depuis(requete), compte(requete), identifiant);
    }

    private static String compte(HttpServletRequest requete) {
        return EtablirLaSessionHttp.compteDeConnexion(requete.getSession(false)).orElse("");
    }
}
