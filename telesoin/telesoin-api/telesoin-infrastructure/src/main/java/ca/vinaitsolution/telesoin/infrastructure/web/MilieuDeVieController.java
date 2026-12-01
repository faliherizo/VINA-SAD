package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.GererLeMilieuDeVie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Milieu de vie au dossier de l'usager (addenda 1, Q15; ADR-0172) : le lire avec son historique, en déclarer un
 * nouveau depuis un jour. Les droits sont ceux de la fiche usager, décidés dans le cas d'utilisation; la saisie se
 * valide dans le domaine, qui dit quoi corriger.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/milieux-de-vie")
public class MilieuDeVieController {

    private final GererLeMilieuDeVie milieux;
    private final FournisseurContexte fournisseurContexte;

    public MilieuDeVieController(GererLeMilieuDeVie milieux, FournisseurContexte fournisseurContexte) {
        this.milieux = milieux;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public GererLeMilieuDeVie.VueMilieuxDeVie consulter(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return milieux.consulter(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLeMilieuDeVie.VueMilieuxDeVie declarer(HttpServletRequest requete, @PathVariable UUID identifiant,
                                                       @RequestBody GererLeMilieuDeVie.CommandeMilieu commande) {
        return milieux.declarer(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant), commande);
    }
}
