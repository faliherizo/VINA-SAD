package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.GererLesComptes;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Comptes d'un établissement, administrés par cet établissement.
 *
 * <p>Le cas d'utilisation existait déjà, complet et éprouvé ; il n'avait <strong>aucune porte
 * HTTP</strong>. Une administration ne pouvait donc rien administrer : les comptes se créaient par
 * migration. C'est ce que ce contrôleur ouvre — sans élargir la règle d'un pouce.
 *
 * <p>Deux propriétés tiennent au cas d'utilisation, non à ce contrôleur, et c'est ce qui les rend
 * fiables : l'établissement du compte créé vient du <strong>contexte</strong> et jamais de la
 * demande, et le rôle d'exploitant de la plateforme ne s'accorde pas depuis ici.
 */
@RestController
@RequestMapping("/api/administration/comptes")
public class AdministrationComptesController {

    private final GererLesComptes gererLesComptes;
    private final FournisseurContexte fournisseurContexte;

    public AdministrationComptesController(GererLesComptes gererLesComptes,
                                           FournisseurContexte fournisseurContexte) {
        this.gererLesComptes = gererLesComptes;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeCreation(
            @NotBlank(message = "L'identifiant de connexion est obligatoire.") String identifiant,
            @NotBlank(message = "Le nom affiché est obligatoire.") String nomAffichage,
            @NotEmpty(message = "Un compte porte au moins un rôle.") Set<String> roles,
            @NotBlank(message = "Un mot de passe initial est obligatoire.") String motDePasseInitial) {
    }

    public record DemandeReinitialisation(@NotBlank String motDePasseInitial) {
    }

    @GetMapping
    public List<GererLesComptes.VueCompte> lister(HttpServletRequest requete) {
        return gererLesComptes.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesComptes.VueCompte creer(HttpServletRequest requete,
                                           @Valid @RequestBody DemandeCreation demande) {
        return gererLesComptes.creer(fournisseurContexte.depuis(requete),
                new GererLesComptes.Creation(demande.identifiant(), demande.nomAffichage(),
                        demande.roles(), demande.motDePasseInitial()));
    }

    @PostMapping("/{identifiant}/reinitialisation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reinitialiser(HttpServletRequest requete, @PathVariable String identifiant,
                              @Valid @RequestBody DemandeReinitialisation demande) {
        gererLesComptes.reinitialiserLeMotDePasse(fournisseurContexte.depuis(requete), identifiant,
                demande.motDePasseInitial());
    }

    @PostMapping("/{identifiant}/desactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLesComptes.desactiver(fournisseurContexte.depuis(requete), identifiant);
    }

    @PostMapping("/{identifiant}/reactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reactiver(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLesComptes.reactiver(fournisseurContexte.depuis(requete), identifiant);
    }
}
