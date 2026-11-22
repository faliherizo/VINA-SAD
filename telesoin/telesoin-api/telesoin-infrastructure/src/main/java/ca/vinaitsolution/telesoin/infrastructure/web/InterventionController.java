package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.intervention.DocumenterUneIntervention;
import ca.vinaitsolution.telesoin.domain.intervention.DepotInterventions;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Documentation des interventions réalisées (section 8 et 10.1 de l'avis).
 *
 * <p>Il n'existe volontairement ni PUT ni DELETE : une note clinique ne se modifie ni ne s'efface
 * (AD-24). La correction passe par {@code /rectification}, qui ajoute une note désignant la
 * précédente.
 */
@RestController
@RequestMapping("/api/interventions")
public class InterventionController {

    private final DocumenterUneIntervention documenterUneIntervention;
    private final FournisseurContexte fournisseurContexte;

    public InterventionController(DocumenterUneIntervention documenterUneIntervention,
                                  FournisseurContexte fournisseurContexte) {
        this.documenterUneIntervention = documenterUneIntervention;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** @param type identifiant d'une valeur de {@code /api/referentiels/type-d-intervention} */
    /** Le service, facultatif, est une valeur active du référentiel des services offerts (critère 3.6). */
    public record DemandeNote(@NotNull UUID type, @NotBlank String resume,
                              @Min(1) int dureeMinutes, UUID alerteLiee, Instant realiseeA, UUID service) {
    }

    /**
     * Le texte corrigé, et pourquoi (Devis 4.7) : la règle du type dit si le motif est exigé, et le
     * domaine le refuse sinon.
     */
    public record DemandeRectification(@NotBlank String resume, String motif) {
    }

    public record VueCharge(long nombreDeNotes, long dureeTotaleMinutes, long usagersRejoints) {
    }

    @GetMapping("/usagers/{identifiantUsager}")
    public Page<DocumenterUneIntervention.VueNote> notes(
            HttpServletRequest requete,
            @PathVariable UUID identifiantUsager,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return documenterUneIntervention.notesDe(contexte(requete),
                new IdentifiantUsager(identifiantUsager), Pagination.de(page, taille));
    }

    @PostMapping("/usagers/{identifiantUsager}")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse consigner(HttpServletRequest requete,
                                                   @PathVariable UUID identifiantUsager,
                                                   @Valid @RequestBody DemandeNote demande) {
        String identifiant = documenterUneIntervention.consigner(contexte(requete),
                new DocumenterUneIntervention.CommandeNote(new IdentifiantUsager(identifiantUsager),
                        demande.type(), demande.resume(), demande.dureeMinutes(),
                        demande.alerteLiee(), demande.realiseeA(), demande.service()));
        return new EspaceUsagerController.Accuse(identifiant, "Intervention consignée.");
    }

    @PostMapping("/{identifiant}/rectification")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse rectifier(HttpServletRequest requete,
                                                   @PathVariable String identifiant,
                                                   @Valid @RequestBody
                                                   DemandeRectification demande) {
        String nouvelle = documenterUneIntervention.rectifier(contexte(requete), identifiant,
                new DocumenterUneIntervention.Rectification(demande.resume(), demande.motif()));
        return new EspaceUsagerController.Accuse(nouvelle,
                "Rectification consignée. La note d'origine demeure lisible.");
    }

    /** Le complément d'une note (Devis 4.6), borné comme la note elle-même. */
    public record DemandeAddenda(@NotBlank @Size(max = 4000) String texte) {
    }

    /** Les types de note que la personne peut consigner, selon ses champs d'exercice (Devis 4.1). */
    @GetMapping("/types-permis")
    public List<DocumenterUneIntervention.VueTypePermis> typesPermis(HttpServletRequest requete) {
        return documenterUneIntervention.typesPermis(contexte(requete));
    }

    /** Ajoute un addenda à une note, qui reste inchangée et non rectifiée (Devis 4.6). */
    @PostMapping("/{identifiant}/addenda")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse completer(HttpServletRequest requete, @PathVariable UUID identifiant,
                                                   @Valid @RequestBody DemandeAddenda demande) {
        String addenda = documenterUneIntervention.completer(contexte(requete), identifiant.toString(),
                demande.texte());
        return new EspaceUsagerController.Accuse(addenda, "Addenda consigné. La note d'origine demeure inchangée.");
    }

    @GetMapping("/charge")
    public VueCharge charge(HttpServletRequest requete,
                            @RequestParam(required = false) Integer jours) {
        DepotInterventions.ChargeIntervention charge =
                documenterUneIntervention.charge(contexte(requete), jours == null ? 30 : jours);
        return new VueCharge(charge.nombreDeNotes(), charge.dureeTotale().toMinutes(),
                charge.usagersRejoints());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
