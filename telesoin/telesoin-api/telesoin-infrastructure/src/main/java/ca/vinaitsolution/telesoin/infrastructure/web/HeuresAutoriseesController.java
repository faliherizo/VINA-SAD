package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.GererLesHeuresAutorisees;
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
 * Heures autorisées en allocation directe (CES/AAD) au dossier de l'usager (addenda 1, Q27; ADR-0174) : les lire avec
 * leur historique, en inscrire de nouvelles. Aucun point d'entrée ne reçoit d'heures effectuées : elles restent au
 * Centre de traitement du CES/AAD. Les droits sont ceux de la fiche usager, décidés dans le cas d'utilisation; la
 * saisie se valide dans le domaine, qui dit quoi corriger.
 */
@RestController
@RequestMapping("/api/registre-usagers/{identifiant}/heures-autorisees")
public class HeuresAutoriseesController {

    private final GererLesHeuresAutorisees heures;
    private final FournisseurContexte fournisseurContexte;

    public HeuresAutoriseesController(GererLesHeuresAutorisees heures, FournisseurContexte fournisseurContexte) {
        this.heures = heures;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public GererLesHeuresAutorisees.VueHeuresAutorisees consulter(HttpServletRequest requete,
                                                                   @PathVariable UUID identifiant) {
        return heures.consulter(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesHeuresAutorisees.VueHeuresAutorisees autoriser(
            HttpServletRequest requete, @PathVariable UUID identifiant,
            @RequestBody GererLesHeuresAutorisees.CommandeAutorisation commande) {
        return heures.autoriser(fournisseurContexte.depuis(requete), new IdentifiantUsager(identifiant), commande);
    }
}
