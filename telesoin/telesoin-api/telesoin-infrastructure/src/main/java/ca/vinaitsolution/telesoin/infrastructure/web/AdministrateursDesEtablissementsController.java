package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ListerLesAdministrateursDUnEtablissement;
import ca.vinaitsolution.telesoin.application.identite.ListerLesAdministrateursDUnEtablissement.VueAdministrateur;
import ca.vinaitsolution.telesoin.application.identite.OuvrirUnAdministrateurDEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-102 — comptes d'administration d'un établissement, vus et ouverts par l'exploitant.
 *
 * <p>Sous {@code /api/exploitation}, donc réservé par la configuration de sécurité au rôle
 * d'exploitant, puis vérifié une seconde fois par chaque cas d'utilisation.
 */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/administrateurs")
public class AdministrateursDesEtablissementsController {

    private final ListerLesAdministrateursDUnEtablissement lister;
    private final OuvrirUnAdministrateurDEtablissement ouvrir;
    private final FournisseurContexte fournisseurContexte;

    public AdministrateursDesEtablissementsController(ListerLesAdministrateursDUnEtablissement lister,
                                                      OuvrirUnAdministrateurDEtablissement ouvrir,
                                                      FournisseurContexte fournisseurContexte) {
        this.lister = lister;
        this.ouvrir = ouvrir;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeOuverture(
            @NotBlank(message = "L'identifiant de connexion est obligatoire.") String identifiant,
            @NotBlank(message = "Le nom affiché est obligatoire.") String nomAffichage,
            @NotBlank(message = "Un mot de passe provisoire est obligatoire.")
            String motDePasseProvisoire) {
    }

    @GetMapping
    public List<VueAdministrateur> lister(HttpServletRequest requete, @PathVariable String code) {
        return lister.executer(fournisseurContexte.depuis(requete), code);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueAdministrateur ouvrir(HttpServletRequest requete, @PathVariable String code,
                                    @Valid @RequestBody DemandeOuverture demande) {
        return ouvrir.executer(fournisseurContexte.depuis(requete), code,
                new OuvrirUnAdministrateurDEtablissement.Ouverture(demande.identifiant(),
                        demande.nomAffichage(), demande.motDePasseProvisoire()));
    }
}
