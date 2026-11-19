package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion;
import ca.vinaitsolution.telesoin.application.plateforme.RedigerLesNotesDeVersion.VueNoteDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.ContenuDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.ElementDeNote;
import ca.vinaitsolution.telesoin.domain.plateforme.PublicDeLaNote;
import ca.vinaitsolution.telesoin.domain.plateforme.RubriqueDeNote;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Devis 15.3 (ADR-0038) — notes de version rédigées et publiées par l'exploitation avant la date
 * d'effet de la mise à jour. Réservé au super-administrateur (porte du transport et cas
 * d'utilisation); une note publiée paraît dans {@code GET /api/nouveautes}.
 */
@RestController
@RequestMapping("/api/exploitation/notes-de-version")
public class NotesDeVersionController {

    private final RedigerLesNotesDeVersion notes;
    private final FournisseurContexte fournisseurContexte;

    public NotesDeVersionController(RedigerLesNotesDeVersion notes, FournisseurContexte fournisseurContexte) {
        this.notes = notes;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeDElement(@NotNull RubriqueDeNote rubrique, @NotNull PublicDeLaNote publicVise,
                                  @NotBlank @Size(max = ElementDeNote.LONGUEUR_DU_TEXTE) String texte) {
    }

    public record DemandeDeNote(@NotBlank @Size(max = ContenuDeLaNote.LONGUEUR_DU_NUMERO) String numeroDeVersion,
                                @NotBlank @Size(max = ContenuDeLaNote.LONGUEUR_DU_TITRE) String titre,
                                @NotNull LocalDate publicationPrevueLe, @NotNull LocalDate dateDEffet,
                                @NotNull @Size(max = ContenuDeLaNote.ELEMENTS_AU_PLUS)
                                List<@Valid @NotNull DemandeDElement> elements) {

        RedigerLesNotesDeVersion.Redaction versRedaction() {
            return new RedigerLesNotesDeVersion.Redaction(numeroDeVersion, titre, publicationPrevueLe, dateDEffet,
                    elements.stream().map(element -> new RedigerLesNotesDeVersion.ElementSaisi(element.rubrique(),
                            element.publicVise(), element.texte())).toList());
        }
    }

    @GetMapping
    public List<VueNoteDeVersion> lister(HttpServletRequest requete) {
        return notes.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueNoteDeVersion rediger(HttpServletRequest requete, @Valid @RequestBody DemandeDeNote demande) {
        return notes.rediger(fournisseurContexte.depuis(requete), demande.versRedaction());
    }

    @PutMapping("/{note}")
    public VueNoteDeVersion modifier(HttpServletRequest requete, @PathVariable UUID note,
                                     @Valid @RequestBody DemandeDeNote demande) {
        return notes.modifier(fournisseurContexte.depuis(requete), note, demande.versRedaction());
    }

    @PostMapping("/{note}/publication")
    public VueNoteDeVersion publier(HttpServletRequest requete, @PathVariable UUID note) {
        return notes.publier(fournisseurContexte.depuis(requete), note);
    }
}
