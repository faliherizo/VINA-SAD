package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.organisation.GererLOrganisation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Territoires, points de service et équipes (section 8 de l'avis).
 *
 * <p>Ces axes structurent les listes et les rapports. Ils ne refusent rien : l'établissement demeure
 * la seule barrière de cloisonnement (AD-05, AD-21).
 */
@RestController
@RequestMapping("/api/organisation")
public class OrganisationController {

    private final GererLOrganisation gererLOrganisation;
    private final FournisseurContexte fournisseurContexte;

    public OrganisationController(GererLOrganisation gererLOrganisation,
                                  FournisseurContexte fournisseurContexte) {
        this.gererLOrganisation = gererLOrganisation;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeTerritoire(@NotBlank String code, @NotBlank String libelle) {
    }

    public record DemandePointDeService(@NotBlank String code, @NotBlank String codeTerritoire,
                                        @NotBlank String libelle, String adresse) {
    }

    public record DemandeEquipe(@NotBlank String codePointDeService, @NotBlank String libelle,
                                @NotEmpty Set<String> membres) {
    }

    public record DemandeMembre(@NotBlank String membre) {
    }

    /** Critère 1.2 : on renomme, on désactive, on réactive — on ne supprime pas. */
    public record DemandeModificationTerritoire(@NotBlank String libelle, boolean actif) {
    }

    /** Type et services : identifiants de valeurs des référentiels de l'organisation. */
    public record DemandeModificationPointDeService(@NotBlank String libelle, String adresse, UUID type,
                                                    Set<UUID> services, boolean actif) {
    }

    @GetMapping("/territoires")
    public List<GererLOrganisation.VueTerritoire> territoires(HttpServletRequest requete) {
        return gererLOrganisation.territoires(contexte(requete));
    }

    @PostMapping("/territoires")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse creerUnTerritoire(HttpServletRequest requete,
                                                           @Valid @RequestBody
                                                           DemandeTerritoire demande) {
        String code = gererLOrganisation.creerUnTerritoire(contexte(requete),
                new GererLOrganisation.CommandeTerritoire(demande.code(), demande.libelle()));
        return new EspaceUsagerController.Accuse(code, "Territoire créé.");
    }

    @PutMapping("/territoires/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modifierUnTerritoire(HttpServletRequest requete, @PathVariable String code,
                                     @Valid @RequestBody DemandeModificationTerritoire demande) {
        gererLOrganisation.modifierUnTerritoire(contexte(requete), code,
                new GererLOrganisation.CommandeModificationTerritoire(demande.libelle(), demande.actif()));
    }

    @PutMapping("/points-de-service/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void modifierUnPointDeService(HttpServletRequest requete, @PathVariable String code,
                                         @Valid @RequestBody DemandeModificationPointDeService demande) {
        gererLOrganisation.modifierUnPointDeService(contexte(requete), code,
                new GererLOrganisation.CommandeModificationPointDeService(demande.libelle(), demande.adresse(),
                        demande.type(), demande.services(), demande.actif()));
    }

    @GetMapping("/points-de-service")
    public List<GererLOrganisation.VuePointDeService> pointsDeService(
            HttpServletRequest requete,
            @RequestParam(required = false) String territoire) {
        return gererLOrganisation.pointsDeService(contexte(requete), territoire);
    }

    @PostMapping("/points-de-service")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse creerUnPointDeService(HttpServletRequest requete,
                                                               @Valid @RequestBody
                                                               DemandePointDeService demande) {
        String code = gererLOrganisation.creerUnPointDeService(contexte(requete),
                new GererLOrganisation.CommandePointDeService(demande.code(),
                        demande.codeTerritoire(), demande.libelle(), demande.adresse()));
        return new EspaceUsagerController.Accuse(code, "Point de service créé.");
    }

    @GetMapping("/equipes")
    public List<GererLOrganisation.VueEquipe> equipes(
            HttpServletRequest requete,
            @RequestParam(required = false) String pointDeService) {
        return gererLOrganisation.equipes(contexte(requete), pointDeService);
    }

    @GetMapping("/mes-equipes")
    public List<GererLOrganisation.VueEquipe> mesEquipes(HttpServletRequest requete) {
        return gererLOrganisation.mesEquipes(contexte(requete));
    }

    @PostMapping("/equipes")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse constituerUneEquipe(HttpServletRequest requete,
                                                             @Valid @RequestBody
                                                             DemandeEquipe demande) {
        String identifiant = gererLOrganisation.constituerUneEquipe(contexte(requete),
                new GererLOrganisation.CommandeEquipe(demande.codePointDeService(),
                        demande.libelle(), demande.membres()));
        return new EspaceUsagerController.Accuse(identifiant, "Équipe constituée.");
    }

    @PostMapping("/equipes/{identifiant}/membres")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void ajouterUnMembre(HttpServletRequest requete, @PathVariable String identifiant,
                                @Valid @RequestBody DemandeMembre demande) {
        gererLOrganisation.ajouterUnMembre(contexte(requete), identifiant, demande.membre());
    }

    @DeleteMapping("/equipes/{identifiant}/membres/{membre}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerUnMembre(HttpServletRequest requete, @PathVariable String identifiant,
                                @PathVariable String membre) {
        gererLOrganisation.retirerUnMembre(contexte(requete), identifiant, membre);
    }

    @PostMapping("/equipes/{identifiant}/desactivation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void desactiver(HttpServletRequest requete, @PathVariable String identifiant) {
        gererLOrganisation.desactiverUneEquipe(contexte(requete), identifiant);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
