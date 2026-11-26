package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.consentement.GererLesConsentementsParFinalite;
import ca.vinaitsolution.telesoin.domain.consentement.DeclarationDeConsentement;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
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
 * Consentements de l'usager par finalité (critère 16.18 du Devis, ADR-0028) : l'état et l'historique de
 * chaque finalité, et la consignation d'un accord, d'un refus ou d'une révocation. Il n'y a ni
 * modification ni suppression : une révocation est une déclaration de plus. Les droits se décident par
 * permission dans le cas d'utilisation.
 */
@RestController
@RequestMapping("/api/registre-usagers")
public class ConsentementsParFinaliteController {

    private final GererLesConsentementsParFinalite gerer;
    private final FournisseurContexte fournisseurContexte;

    public ConsentementsParFinaliteController(GererLesConsentementsParFinalite gerer,
                                              FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * {@code finalite} et {@code moyen} : identifiants de valeurs des référentiels
     * « finalite-de-consentement » et « moyen-de-recueil-du-consentement »; {@code versionDuTexte} :
     * référence du texte présenté, exigée pour un accord ou un refus.
     */
    public record DemandeDeDeclaration(@NotNull UUID finalite, @NotNull DeclarationDeConsentement.Nature nature,
                                       @NotNull UUID moyen, @Size(max = 64) String versionDuTexte,
                                       @Size(max = 512) String motif) {
    }

    @GetMapping("/{identifiant}/consentements-par-finalite")
    public List<GererLesConsentementsParFinalite.VueFinalite> consulter(HttpServletRequest requete,
                                                                       @PathVariable UUID identifiant) {
        return gerer.consulter(contexte(requete), new IdentifiantUsager(identifiant));
    }

    @PostMapping("/{identifiant}/consentements-par-finalite")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse declarer(HttpServletRequest requete, @PathVariable UUID identifiant,
                                                  @Valid @RequestBody DemandeDeDeclaration demande) {
        UUID declaration = gerer.declarer(contexte(requete), new IdentifiantUsager(identifiant),
                new GererLesConsentementsParFinalite.Declaration(demande.finalite(), demande.nature(), demande.moyen(),
                        demande.versionDuTexte(), demande.motif()));
        return new EspaceUsagerController.Accuse(declaration.toString(), "Déclaration consignée.");
    }

    /** Devis 16.18 (US-472) : ce que l'usager déclare lui-même; le moyen et le texte sont fixés par le serveur. */
    public record DemandePourSoi(@NotNull UUID finalite, @NotNull DeclarationDeConsentement.Nature nature,
                                 @Size(max = 512) String motif) {
    }

    @GetMapping("/{identifiant}/mes-consentements")
    public List<GererLesConsentementsParFinalite.VueFinalite> consulterPourSoi(HttpServletRequest requete,
                                                                              @PathVariable UUID identifiant) {
        return gerer.consulterPourSoi(contexte(requete), new IdentifiantUsager(identifiant));
    }

    @PostMapping("/{identifiant}/mes-consentements")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse declarerPourSoi(HttpServletRequest requete, @PathVariable UUID identifiant,
                                                         @Valid @RequestBody DemandePourSoi demande) {
        UUID declaration = gerer.declarerPourSoi(contexte(requete), new IdentifiantUsager(identifiant),
                demande.finalite(), demande.nature(), demande.motif());
        return new EspaceUsagerController.Accuse(declaration.toString(), "Déclaration consignée.");
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
