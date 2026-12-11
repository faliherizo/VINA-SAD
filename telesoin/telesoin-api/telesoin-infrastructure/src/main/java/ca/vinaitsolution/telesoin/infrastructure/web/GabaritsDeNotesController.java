package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.intervention.DefinirLesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.intervention.VersionsDesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.VersionDeGabarit;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import ca.vinaitsolution.telesoin.domain.questionnaire.SituationDeSaisie;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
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
 * Administration des gabarits de notes (critères 4.9 et 4.10, ADR-0057, ADR-0219) : le cycle des formulaires —
 * essai sans publication, publication d'une version, versions publiées, retrait daté et motivé.
 *
 * <p>Le PUT publie : il ajoute une version, la précédente reste. L'essai est un POST qui n'écrit rien. Le
 * retrait est un POST distinct, consigné en ajout seul; il ne se reprend pas — republier rend le gabarit.
 */
@RestController
@RequestMapping("/api/interventions/gabarits")
public class GabaritsDeNotesController {

    private final DefinirLesGabaritsDeNotes definir;
    private final VersionsDesGabaritsDeNotes versions;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public GabaritsDeNotesController(DefinirLesGabaritsDeNotes definir, VersionsDesGabaritsDeNotes versions,
                                     FournisseurContexte fournisseurContexte, Clock horloge) {
        this.definir = definir;
        this.versions = versions;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge;
    }

    /** Une définition de gabarit; {@code actif} à faux publie une version inactive (forme d'avant US-615). */
    public record DemandeGabarit(@NotBlank @Size(max = 120) String libelle, UUID type,
                                 @NotBlank @Size(max = 4000) String texte,
                                 @Valid QuestionnaireController.ApplicabiliteSaisie applicabilite, boolean actif) {
    }

    /** La situation d'exemple sur laquelle l'essai évalue le ciblage; tout peut manquer. */
    public record SituationDExemple(@Size(max = 64) String profession, Set<@Size(max = 64) String> roles,
                                    Set<@Size(max = 64) String> services, Set<@Size(max = 64) String> programmes,
                                    @Size(max = 64) String territoire, @Size(max = 64) String contexte) {
    }

    public record DemandeEssaiDeGabarit(@NotNull @Valid DemandeGabarit gabarit, @Valid SituationDExemple situation) {
    }

    public record DemandeRetraitDeGabarit(Instant effectifA, @NotBlank @Size(max = 500) String motif) {
    }

    public record VueRetraitDeGabarit(String code, int version, Instant effectifA, Instant consigneA, String auteur,
                                      String motif) {
    }

    /** Une version publiée, avec son état à l'instant de la lecture et son retrait s'il en a un. */
    public record VueGabaritAdministre(String code, int version, String libelle, String type, String texte,
                                       QuestionnaireController.ApplicabiliteSaisie applicabilite, boolean actif,
                                       String definiPar, Instant definiA, String etat, VueRetraitDeGabarit retrait) {
    }

    /** L'essai : la version que la publication produirait, et son verdict dans la situation d'exemple. */
    public record VueEssaiDeGabarit(int version, boolean propose, List<String> motifs, String type, String texte) {
    }

    @GetMapping
    public List<VueGabaritAdministre> gabarits(HttpServletRequest requete) {
        Instant maintenant = horloge.instant();
        return versions.lister(contexte(requete)).stream().map(version -> vue(version, maintenant)).toList();
    }

    @GetMapping("/{code}/versions")
    public List<VueGabaritAdministre> versions(HttpServletRequest requete, @PathVariable String code) {
        Instant maintenant = horloge.instant();
        return versions.versions(contexte(requete), code).stream().map(version -> vue(version, maintenant)).toList();
    }

    @PutMapping("/{code}")
    public NotesProgressivesController.VueGabarit definir(HttpServletRequest requete, @PathVariable String code,
                                                          @Valid @RequestBody DemandeGabarit demande) {
        return NotesProgressivesController.vue(definir.definir(contexte(requete), code, definition(demande)));
    }

    @PostMapping("/{code}/essai")
    public VueEssaiDeGabarit essayer(HttpServletRequest requete, @PathVariable String code,
                                     @Valid @RequestBody DemandeEssaiDeGabarit demande) {
        DefinirLesGabaritsDeNotes.Essai essai = definir.essayer(contexte(requete), code,
                definition(demande.gabarit()), situation(demande.situation()));
        return new VueEssaiDeGabarit(essai.version().version(), essai.estPropose(), essai.motifs(),
                essai.amorce().type() == null ? null : essai.amorce().type().valeur().toString(),
                essai.amorce().texte());
    }

    @PostMapping("/{code}/versions/{version}/retrait")
    @ResponseStatus(HttpStatus.CREATED)
    public VueRetraitDeGabarit retirer(HttpServletRequest requete, @PathVariable String code,
                                       @PathVariable int version, @Valid @RequestBody DemandeRetraitDeGabarit demande) {
        return vue(versions.retirer(contexte(requete),
                new VersionsDesGabaritsDeNotes.Commande(code, version, demande.effectifA(), demande.motif())));
    }

    private static GabaritDeNote.Definition definition(DemandeGabarit demande) {
        QuestionnaireController.ApplicabiliteSaisie regle = demande.applicabilite();
        Applicabilite applicabilite = regle == null ? Applicabilite.UNIVERSELLE : new Applicabilite(
                regle.professions(), regle.roles(), regle.services(), regle.programmes(), regle.territoires(),
                regle.contextes());
        return new GabaritDeNote.Definition(demande.libelle(),
                demande.type() == null ? null : new IdentifiantValeur(demande.type()), demande.texte(), applicabilite,
                demande.actif());
    }

    private static SituationDeSaisie situation(SituationDExemple exemple) {
        if (exemple == null) {
            return SituationDeSaisie.inconnue();
        }
        return new SituationDeSaisie(facultatif(exemple.profession()), exemple.roles(), exemple.services(),
                exemple.programmes(), facultatif(exemple.territoire()), facultatif(exemple.contexte()));
    }

    private static Optional<String> facultatif(String valeur) {
        return valeur == null || valeur.isBlank() ? Optional.empty() : Optional.of(valeur.trim());
    }

    private static VueGabaritAdministre vue(VersionDeGabarit version, Instant maintenant) {
        GabaritDeNote gabarit = version.gabarit();
        return new VueGabaritAdministre(gabarit.code(), gabarit.version(), gabarit.libelle(),
                gabarit.type() == null ? null : gabarit.type().valeur().toString(), gabarit.texte(),
                QuestionnaireController.versSaisie(gabarit.applicabilite()), gabarit.actif(), gabarit.definiPar(),
                gabarit.definiA(), version.etatA(maintenant).name(),
                version.retrait().map(GabaritsDeNotesController::vue).orElse(null));
    }

    private static VueRetraitDeGabarit vue(RetraitDeVersion retrait) {
        return new VueRetraitDeGabarit(retrait.code(), retrait.numeroVersion(), retrait.effectifA(),
                retrait.consigneA(), retrait.auteur(), retrait.motif());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
