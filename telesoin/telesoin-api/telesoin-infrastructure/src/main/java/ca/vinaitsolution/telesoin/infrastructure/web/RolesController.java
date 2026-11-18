package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.GererLesRoles;
import ca.vinaitsolution.telesoin.domain.identite.PorteeDuRole;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** US-204 — rôles de l'établissement, composés de permissions et attribués aux comptes. */
@RestController
@RequestMapping("/api/administration/roles")
public class RolesController {

    private final GererLesRoles gerer;
    private final FournisseurContexte fournisseurContexte;

    public RolesController(GererLesRoles gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeDeRole(String code, String libelle, Set<String> permissions) {

        GererLesRoles.Composition versComposition() {
            return new GererLesRoles.Composition(code, libelle, permissions == null ? Set.of() : permissions);
        }
    }

    @GetMapping
    public List<GererLesRoles.VueRole> lister(HttpServletRequest requete) {
        return gerer.lister(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/permissions")
    public List<String> permissions(HttpServletRequest requete) {
        return gerer.permissionsComposables(fournisseurContexte.depuis(requete));
    }

    /** FONC-T05 : les versions publiées du rôle et ses attributions, du plus récent au plus ancien. */
    @GetMapping("/{id}/historique")
    public GererLesRoles.VueHistorique historique(HttpServletRequest requete, @PathVariable UUID id) {
        return gerer.historique(fournisseurContexte.depuis(requete), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesRoles.VueRole creer(HttpServletRequest requete, @RequestBody DemandeDeRole demande) {
        return gerer.creer(fournisseurContexte.depuis(requete), demande.versComposition());
    }

    @PutMapping("/{id}")
    public GererLesRoles.VueRole modifier(HttpServletRequest requete, @PathVariable UUID id,
                                          @RequestBody DemandeDeRole demande) {
        return gerer.modifier(fournisseurContexte.depuis(requete), id, demande.versComposition());
    }

    @PostMapping("/{id}/desactivation")
    public GererLesRoles.VueRole desactiver(HttpServletRequest requete, @PathVariable UUID id) {
        return gerer.desactiver(fournisseurContexte.depuis(requete), id);
    }

    @PostMapping("/{id}/reactivation")
    public GererLesRoles.VueRole reactiver(HttpServletRequest requete, @PathVariable UUID id) {
        return gerer.reactiver(fournisseurContexte.depuis(requete), id);
    }

    /** Portée demandée : « ETABLISSEMENT » ou « EQUIPE ». */
    public record DemandeDePortee(@NotNull PorteeDuRole portee) {
    }

    @PutMapping("/{id}/portee")
    public GererLesRoles.VueRole porter(HttpServletRequest requete, @PathVariable UUID id,
                                        @Valid @RequestBody DemandeDePortee demande) {
        return gerer.porter(fournisseurContexte.depuis(requete), id, demande.portee());
    }

    @PutMapping("/{id}/comptes/{compte}")
    public GererLesRoles.VueRole attribuer(HttpServletRequest requete, @PathVariable UUID id,
                                           @PathVariable String compte) {
        return gerer.attribuer(fournisseurContexte.depuis(requete), id, compte);
    }

    @DeleteMapping("/{id}/comptes/{compte}")
    public GererLesRoles.VueRole retirer(HttpServletRequest requete, @PathVariable UUID id,
                                         @PathVariable String compte) {
        return gerer.retirer(fournisseurContexte.depuis(requete), id, compte);
    }
}
