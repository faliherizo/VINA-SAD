package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.Demande;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonDuCompte;
import ca.vinaitsolution.telesoin.application.identite.PreparerLesLiaisonsInstitutionnelles.VueLiaisonPreparee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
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
 * Critères 18.1, 18.8, 18.12 (ADR-0261) — la liaison institutionnelle qu'une administration prépare pour un compte de
 * son établissement, sous l'adresse des comptes dont elle relève. L'établissement vient du contexte, jamais de la
 * demande; la permission est celle de l'administration des comptes.
 */
@RestController
@RequestMapping("/api/administration/comptes")
public class LiaisonsPrepareesController {

    private final PreparerLesLiaisonsInstitutionnelles preparer;
    private final FournisseurContexte fournisseurContexte;

    public LiaisonsPrepareesController(PreparerLesLiaisonsInstitutionnelles preparer,
                                       FournisseurContexte fournisseurContexte) {
        this.preparer = preparer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'identité attendue : l'identifiant d'objet Entra ID, le sujet, ou les deux; leur forme est jugée au domaine. */
    public record DemandeDePreparation(@Size(max = 64) String objet, @Size(max = 255) String sujet) {
    }

    @Operation(summary = "Liaisons Entra ID préparées en attente dans l'établissement",
            description = "Permission identite.comptes.gerer. Les liaisons ouvertes, ni consommées ni révoquées "
                    + "(ADR-0261).")
    @GetMapping("/liaisons-preparees")
    public List<VueLiaisonPreparee> enAttente(HttpServletRequest requete) {
        return preparer.enAttente(fournisseurContexte.depuis(requete));
    }

    @Operation(summary = "État de la liaison institutionnelle d'un compte : liée, préparée en attente, ou aucune",
            description = "Permission identite.comptes.gerer. 404 si le compte n'est pas de l'établissement "
                    + "(ADR-0261).")
    @GetMapping("/{identifiant}/liaison-institutionnelle")
    public VueLiaisonDuCompte consulter(HttpServletRequest requete, @PathVariable String identifiant) {
        return preparer.consulter(fournisseurContexte.depuis(requete), identifiant);
    }

    @Operation(summary = "Préparer la liaison Entra ID d'un compte (identifiant d'objet oid, ou sujet attendu)",
            description = "Permission identite.comptes.gerer. 422 si le compte est déjà lié, si l'identité ouvre ou "
                    + "est attendue pour un autre compte, ou si une liaison attend déjà; échéance "
                    + "liaisonPrepareeJours (ADR-0261).")
    @PostMapping("/{identifiant}/liaison-preparee")
    @ResponseStatus(HttpStatus.CREATED)
    public VueLiaisonPreparee preparer(HttpServletRequest requete, @PathVariable String identifiant,
                                       @Valid @RequestBody DemandeDePreparation demande) {
        return preparer.preparer(fournisseurContexte.depuis(requete), identifiant,
                new Demande(demande.objet(), demande.sujet()));
    }

    @Operation(summary = "Révoquer la liaison Entra ID préparée d'un compte",
            description = "Permission identite.comptes.gerer. 422 si aucune liaison préparée n'attend (ADR-0261).")
    @PostMapping("/{identifiant}/liaison-preparee/revocation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revoquer(HttpServletRequest requete, @PathVariable String identifiant) {
        preparer.revoquer(fournisseurContexte.depuis(requete), identifiant);
    }
}
