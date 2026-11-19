package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.ParametresDEtablissement;
import ca.vinaitsolution.telesoin.application.soutien.AgirSousAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.DeciderDesAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.DemanderUnAccesDeSoutien;
import ca.vinaitsolution.telesoin.application.soutien.VueAccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.PorteeDuSoutien;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Accès de soutien encadré (critère 16.7 du Devis, ADR-0037).
 *
 * <p>Deux portes : l'exploitation ({@code /api/exploitation/…}, réservée au soutien de la plateforme)
 * demande et lit sous un accès en cours; l'administration de l'établissement
 * ({@code /api/administration/soutien/…}, par permission) voit, approuve, refuse, révoque et consulte les
 * actes. Toute décision passe par la réauthentification récente qu'exige une modification
 * d'administration (ADR-0025). Les droits se décident dans les cas d'utilisation.
 */
@RestController
public class AccesDeSoutienController {

    private final DemanderUnAccesDeSoutien demander;
    private final DeciderDesAccesDeSoutien decider;
    private final AgirSousAccesDeSoutien agir;
    private final ParametresDEtablissement parametres;
    private final FournisseurContexte fournisseurContexte;

    public AccesDeSoutienController(DemanderUnAccesDeSoutien demander, DeciderDesAccesDeSoutien decider,
                                    AgirSousAccesDeSoutien agir, ParametresDEtablissement parametres,
                                    FournisseurContexte fournisseurContexte) {
        this.demander = demander;
        this.decider = decider;
        this.agir = agir;
        this.parametres = parametres;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record Demande(@NotBlank @Size(max = DemandeDeSoutien.LONGUEUR_DU_MOTIF) String motif,
                          @NotBlank @Size(max = DemandeDeSoutien.LONGUEUR_DE_LA_REFERENCE) String referenceDuBillet,
                          @NotEmpty Set<@NotNull PorteeDuSoutien> portees,
                          @NotNull @Min(1) @Max(MAXIMUM_DES_HEURES) Integer heures) {
    }

    /** {@code heures} vide : la durée demandée. */
    public record Approbation(@Min(1) @Max(MAXIMUM_DES_HEURES) Integer heures) {
    }

    public record Motif(@NotBlank @Size(max = DemandeDeSoutien.LONGUEUR_DU_MOTIF) String motif) {
    }

    /** Borne de saisie seulement; le plafond qui décide est celui de l'établissement. */
    static final int MAXIMUM_DES_HEURES = 720;

    @PostMapping("/api/exploitation/etablissements/{code}/soutien")
    @ResponseStatus(HttpStatus.CREATED)
    public VueAccesDeSoutien demander(HttpServletRequest requete, @PathVariable String code,
                                      @Valid @RequestBody Demande demande) {
        return demander.demander(contexte(requete), code, new DemandeDeSoutien(demande.motif(),
                demande.referenceDuBillet(), demande.portees(), demande.heures()));
    }

    @GetMapping("/api/exploitation/soutien")
    public List<VueAccesDeSoutien> demandes(HttpServletRequest requete) {
        return demander.lister(contexte(requete));
    }

    @GetMapping("/api/exploitation/etablissements/{code}/soutien/{acces}/configuration")
    public List<AgirSousAccesDeSoutien.VueParametres> configuration(HttpServletRequest requete,
                                                                   @PathVariable String code,
                                                                   @PathVariable UUID acces) {
        return agir.configuration(contexte(requete), code, acces);
    }

    @GetMapping("/api/exploitation/etablissements/{code}/soutien/{acces}/journal")
    public Page<AgirSousAccesDeSoutien.VueEntree> journal(HttpServletRequest requete, @PathVariable String code,
                                                         @PathVariable UUID acces,
                                                         @RequestParam(required = false) LocalDate du,
                                                         @RequestParam(required = false) LocalDate au,
                                                         @RequestParam(required = false) Integer page,
                                                         @RequestParam(required = false) Integer taille) {
        ZoneId fuseau = parametres.fuseau(new IdentifiantEtablissement(code));
        return agir.journal(contexte(requete), code, acces, du == null ? null : du.atStartOfDay(fuseau).toInstant(),
                au == null ? null : finDuJour(au, fuseau), Pagination.de(page, taille));
    }

    @GetMapping("/api/administration/soutien/acces")
    public List<VueAccesDeSoutien> acces(HttpServletRequest requete) {
        return decider.lister(contexte(requete));
    }

    @GetMapping("/api/administration/soutien/acces/en-cours")
    public List<VueAccesDeSoutien> enCours(HttpServletRequest requete) {
        return decider.enCours(contexte(requete));
    }

    @GetMapping("/api/administration/soutien/acces/{acces}/actes")
    public List<VueAccesDeSoutien.VueActe> actes(HttpServletRequest requete, @PathVariable UUID acces) {
        return decider.actes(contexte(requete), acces);
    }

    @PostMapping("/api/administration/soutien/acces/{acces}/approbation")
    public VueAccesDeSoutien approuver(HttpServletRequest requete, @PathVariable UUID acces,
                                       @Valid @RequestBody Approbation approbation) {
        return decider.approuver(contexte(requete), acces, approbation.heures());
    }

    @PostMapping("/api/administration/soutien/acces/{acces}/refus")
    public VueAccesDeSoutien refuser(HttpServletRequest requete, @PathVariable UUID acces,
                                     @Valid @RequestBody Motif motif) {
        return decider.refuser(contexte(requete), acces, motif.motif());
    }

    @PostMapping("/api/administration/soutien/acces/{acces}/revocation")
    public VueAccesDeSoutien revoquer(HttpServletRequest requete, @PathVariable UUID acces,
                                      @Valid @RequestBody Motif motif) {
        return decider.revoquer(contexte(requete), acces, motif.motif());
    }

    private static Instant finDuJour(LocalDate au, ZoneId fuseau) {
        return au.plusDays(1).atStartOfDay(fuseau).toInstant();
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
