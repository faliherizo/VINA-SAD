package ca.vinaitsolution.telesoin.infrastructure.web.externe;

import ca.vinaitsolution.telesoin.application.partenaire.PiecesDeposeesParLesPartenaires.VueDepot;
import ca.vinaitsolution.telesoin.application.partenaire.ServicesDeclaresParLesPartenaires.VueServiceDeclare;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePortail;
import ca.vinaitsolution.telesoin.infrastructure.web.PiecesDeposeesController;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController.DemandeReponse;
import ca.vinaitsolution.telesoin.infrastructure.web.PortailPartenaireController.DemandeTexte;
import ca.vinaitsolution.telesoin.infrastructure.web.ServicesDeclaresController;
import ca.vinaitsolution.telesoin.infrastructure.web.ServicesDeclaresController.DemandeService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * API d'échange externe, version 1 : ce qu'un système partenaire fait au portail, de système à système (critères
 * 8.4 et 19.2 du Devis, ADR-0096).
 *
 * <p>Une façade versionnée, sans logique propre : chaque adresse exige son scope, puis passe aux mêmes points
 * d'entrée — donc aux mêmes cas d'utilisation (ADR-0047, ADR-0089) — que le portail. Le partenaire, ses mandats, le
 * consentement de l'usager et l'établissement y sont vérifiés de la même manière, sous le compte de service du
 * client. Les adresses de la version 1 ne changent plus : une rupture de contrat ouvre {@code /api/externe/v2}.
 */
@RestController
@RequestMapping("/api/externe/v1")
@Tag(name = "API d'échange externe v1", description = "Échanges de système à système avec les partenaires, par jeton "
        + "OAuth2 et scopes accordés par l'établissement (critères 8.4 et 19.2, ADR-0096)")
@SecurityRequirement(name = "jetonOAuth2")
public class ApiExterneDesPartenairesController {

    private final PortailPartenaireController portail;
    private final ServicesDeclaresController services;
    private final PiecesDeposeesController pieces;

    public ApiExterneDesPartenairesController(PortailPartenaireController portail, ServicesDeclaresController services,
                                              PiecesDeposeesController pieces) {
        this.portail = portail;
        this.services = services;
        this.pieces = pieces;
    }

    /** Les avis, les demandes orientées vers le partenaire et ses mandats. */
    @GetMapping("/portail")
    @PreAuthorize(ScopesExiges.DEMANDES_LIRE)
    public VuePortail portail(HttpServletRequest requete) {
        return portail.consulter(requete);
    }

    @PostMapping("/orientations/{orientation}/reponse")
    @PreAuthorize(ScopesExiges.DEMANDES_REPONDRE)
    public VuePortail repondre(HttpServletRequest requete, @PathVariable String orientation,
                               @RequestBody DemandeReponse demande) {
        return portail.repondre(requete, orientation, demande);
    }

    @PostMapping("/orientations/{orientation}/commentaires")
    @PreAuthorize(ScopesExiges.DEMANDES_REPONDRE)
    public VuePortail commenter(HttpServletRequest requete, @PathVariable String orientation,
                                @RequestBody DemandeTexte demande) {
        return portail.commenter(requete, orientation, demande);
    }

    @PostMapping("/mandats/{mandat}/messages")
    @PreAuthorize(ScopesExiges.MANDATS_ECHANGER)
    public VuePortail ecrire(HttpServletRequest requete, @PathVariable String mandat,
                             @RequestBody DemandeTexte demande) {
        return portail.ecrire(requete, mandat, demande);
    }

    @GetMapping("/services-declares")
    @PreAuthorize(ScopesExiges.DEMANDES_LIRE)
    public List<VueServiceDeclare> servicesDeclares(HttpServletRequest requete) {
        return services.mesServices(requete);
    }

    @PostMapping("/mandats/{mandat}/services-declares")
    @PreAuthorize(ScopesExiges.SERVICES_DECLARER)
    @ResponseStatus(HttpStatus.CREATED)
    public List<VueServiceDeclare> declarer(HttpServletRequest requete, @PathVariable String mandat,
                                            @Valid @RequestBody DemandeService demande) {
        return services.declarer(requete, mandat, demande);
    }

    @GetMapping("/pieces-deposees")
    @PreAuthorize(ScopesExiges.DEMANDES_LIRE)
    public List<VueDepot> piecesDeposees(HttpServletRequest requete) {
        return pieces.mesDepots(requete);
    }

    /** Le dépôt arrive en quarantaine, contrôlé à la réception comme au portail (ADR-0089). */
    @PostMapping(path = "/mandats/{mandat}/pieces-deposees", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize(ScopesExiges.PIECES_DEPOSER)
    @ResponseStatus(HttpStatus.CREATED)
    public List<VueDepot> deposer(HttpServletRequest requete, @PathVariable String mandat,
                                  @RequestParam("titre") String titre, @RequestParam("fichier") MultipartFile fichier) {
        return pieces.deposer(requete, mandat, titre, fichier);
    }
}
