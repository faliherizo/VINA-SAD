package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.intervention.DefinirLesGabaritsDeNotes;
import ca.vinaitsolution.telesoin.application.intervention.RedigerUneNote;
import ca.vinaitsolution.telesoin.domain.intervention.BrouillonDeNote;
import ca.vinaitsolution.telesoin.domain.intervention.GabaritDeNote;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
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
 * Rédaction progressive des notes d'intervention et gabarits ciblés (critères 4.5 et 4.9, ADR-0057).
 *
 * <p>Le PUT et le DELETE portent sur le <strong>brouillon</strong>, jamais sur une note : un brouillon se
 * réécrit au fil de la frappe et se supprime par son auteur, tandis qu'une note, une fois inscrite, ne se
 * modifie ni ne s'efface (AD-24). L'inscription est un POST distinct, geste explicite qui produit la note.
 */
@RestController
@RequestMapping("/api/interventions")
public class NotesProgressivesController {

    private final RedigerUneNote rediger;
    private final DefinirLesGabaritsDeNotes gabarits;
    private final FournisseurContexte fournisseurContexte;

    public NotesProgressivesController(RedigerUneNote rediger, DefinirLesGabaritsDeNotes gabarits,
                                       FournisseurContexte fournisseurContexte) {
        this.rediger = rediger;
        this.gabarits = gabarits;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'ouverture : le gabarit choisi (son code) et le contexte d'intervention déclaré, tous deux facultatifs. */
    public record DemandeOuverture(@Size(max = 64) String gabarit, @Size(max = 64) String contexte) {
    }

    /**
     * L'état courant de la rédaction; tout peut manquer, les bornes de la note s'appliquent. Le service est une
     * valeur du référentiel des services offerts, vérifiée à l'inscription (critère 3.6).
     */
    public record DemandeEnregistrement(UUID type, @Size(max = 4000) String texte, Integer dureeMinutes,
                                        Instant realiseeA, UUID service) {
    }

    public record VueBrouillon(String identifiant, String gabarit, String type, String texte, Integer dureeMinutes,
                               Instant realiseeA, String statut, Instant ouvertA, Instant modifieA, String note,
                               String service) {
    }

    public record VueGabarit(String code, int version, String libelle, String type, String texte,
                             QuestionnaireController.ApplicabiliteSaisie applicabilite, boolean actif,
                             String definiPar, Instant definiA) {
    }

    /** Une définition de gabarit; {@code actif} à faux retire le gabarit. */
    public record DemandeGabarit(@NotBlank @Size(max = 120) String libelle, UUID type,
                                 @NotBlank @Size(max = 4000) String texte,
                                 @Valid QuestionnaireController.ApplicabiliteSaisie applicabilite, boolean actif) {
    }

    @GetMapping("/usagers/{usager}/gabarits")
    public List<VueGabarit> gabaritsProposes(HttpServletRequest requete, @PathVariable UUID usager,
                                             @RequestParam(required = false) String contexte) {
        return rediger.gabaritsProposes(contexte(requete), new IdentifiantUsager(usager), contexte).stream()
                .map(NotesProgressivesController::vue).toList();
    }

    @GetMapping("/usagers/{usager}/brouillons")
    public List<VueBrouillon> mesBrouillons(HttpServletRequest requete, @PathVariable UUID usager) {
        return rediger.mesBrouillons(contexte(requete), new IdentifiantUsager(usager)).stream()
                .map(NotesProgressivesController::vue).toList();
    }

    @PostMapping("/usagers/{usager}/brouillons")
    @ResponseStatus(HttpStatus.CREATED)
    public VueBrouillon ouvrir(HttpServletRequest requete, @PathVariable UUID usager,
                               @Valid @RequestBody DemandeOuverture demande) {
        return vue(rediger.ouvrir(contexte(requete), new IdentifiantUsager(usager),
                new RedigerUneNote.Ouverture(demande.gabarit(), demande.contexte())));
    }

    @GetMapping("/usagers/{usager}/brouillons/{brouillon}")
    public VueBrouillon reprendre(HttpServletRequest requete, @PathVariable UUID usager,
                                  @PathVariable UUID brouillon) {
        return vue(rediger.reprendre(contexte(requete), new IdentifiantUsager(usager), brouillon));
    }

    @PutMapping("/usagers/{usager}/brouillons/{brouillon}")
    public VueBrouillon enregistrer(HttpServletRequest requete, @PathVariable UUID usager,
                                    @PathVariable UUID brouillon, @Valid @RequestBody DemandeEnregistrement demande) {
        return vue(rediger.enregistrer(contexte(requete), new IdentifiantUsager(usager), brouillon,
                new BrouillonDeNote.Contenu(demande.type() == null ? null : new IdentifiantValeur(demande.type()),
                        demande.texte(), demande.dureeMinutes(), demande.realiseeA(),
                        demande.service() == null ? null : new IdentifiantValeur(demande.service()))));
    }

    @DeleteMapping("/usagers/{usager}/brouillons/{brouillon}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable UUID brouillon) {
        rediger.supprimer(contexte(requete), new IdentifiantUsager(usager), brouillon);
    }

    @PostMapping("/usagers/{usager}/brouillons/{brouillon}/inscription")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse inscrire(HttpServletRequest requete, @PathVariable UUID usager,
                                                  @PathVariable UUID brouillon) {
        String note = rediger.inscrire(contexte(requete), new IdentifiantUsager(usager), brouillon);
        return new EspaceUsagerController.Accuse(note, "Note inscrite au dossier.");
    }

    @GetMapping("/gabarits")
    public List<VueGabarit> gabarits(HttpServletRequest requete) {
        return gabarits.lister(contexte(requete)).stream().map(NotesProgressivesController::vue).toList();
    }

    @PutMapping("/gabarits/{code}")
    public VueGabarit definir(HttpServletRequest requete, @PathVariable String code,
                              @Valid @RequestBody DemandeGabarit demande) {
        QuestionnaireController.ApplicabiliteSaisie regle = demande.applicabilite();
        Applicabilite applicabilite = regle == null ? Applicabilite.UNIVERSELLE : new Applicabilite(
                regle.professions(), regle.roles(), regle.services(), regle.programmes(), regle.territoires(),
                regle.contextes());
        return vue(gabarits.definir(contexte(requete), code, new GabaritDeNote.Definition(demande.libelle(),
                demande.type() == null ? null : new IdentifiantValeur(demande.type()), demande.texte(), applicabilite,
                demande.actif())));
    }

    private static VueBrouillon vue(BrouillonDeNote brouillon) {
        BrouillonDeNote.Contenu contenu = brouillon.contenu();
        return new VueBrouillon(brouillon.identifiant().toString(), brouillon.gabarit().orElse(null),
                contenu.type() == null ? null : contenu.type().valeur().toString(), contenu.texte(),
                contenu.dureeMinutes(), contenu.realiseeA(), brouillon.statut().name(), brouillon.ouvertA(),
                brouillon.modifieA(), brouillon.note().map(UUID::toString).orElse(null),
                contenu.service() == null ? null : contenu.service().valeur().toString());
    }

    private static VueGabarit vue(GabaritDeNote gabarit) {
        return new VueGabarit(gabarit.code(), gabarit.version(), gabarit.libelle(),
                gabarit.type() == null ? null : gabarit.type().valeur().toString(), gabarit.texte(),
                QuestionnaireController.versSaisie(gabarit.applicabilite()), gabarit.actif(), gabarit.definiPar(),
                gabarit.definiA());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
