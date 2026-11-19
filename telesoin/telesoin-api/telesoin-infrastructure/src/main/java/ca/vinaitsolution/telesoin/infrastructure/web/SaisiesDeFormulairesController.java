package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.SaisieEnCours;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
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
 * Saisie progressive des formulaires de l'intervenant (critères 4.4, 4.5 et 4.9, ADR-0032) : les
 * formulaires applicables, l'ouverture préremplie, la sauvegarde au fil de la saisie, la reprise, la
 * finalisation en fiche et l'abandon. Chaque adresse nomme l'usager : c'est à son dossier que le
 * journal rattache l'acte.
 */
@RestController
@RequestMapping("/api/formulaires")
public class SaisiesDeFormulairesController {

    private final SaisirUnFormulaire saisir;
    private final FournisseurContexte fournisseurContexte;

    public SaisiesDeFormulairesController(SaisirUnFormulaire saisir, FournisseurContexte fournisseurContexte) {
        this.saisir = saisir;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeOuverture(@Size(max = 64) String contexte) {
    }

    public record DemandeReponses(@Size(max = 500) Map<String, @Size(max = 1024) String> reponses) {
    }

    public record VueOrigine(String source, String libelle, String valeurLue, Instant dateDeLaDonnee) {
    }

    /** Une saisie, la version qu'elle remplit et la date du jour que l'écran prête à ses expressions. */
    public record VueSaisie(UUID identifiant, FormulairesController.VueFormulaire formulaire, String statut,
                            Map<String, String> reponses, Map<String, VueOrigine> origines, String contexte,
                            Instant ouverteA, Instant modifieeA, LocalDate aujourdhui) {
    }

    public record VueResumeSaisie(UUID identifiant, String codeFormulaire, int numeroVersion, Instant ouverteA,
                                  Instant modifieeA, int nombreDeReponses) {
    }

    public record VueEnregistrement(Instant modifieeA) {
    }

    @GetMapping("/usagers/{usager}/applicables")
    public List<FormulairesController.VueFormulaire> applicables(HttpServletRequest requete, @PathVariable UUID usager,
                                                                 @RequestParam(required = false) @Size(max = 64)
                                                                 String contexte) {
        return saisir.applicables(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), contexte).stream()
                .map(FormulairesController::versVue).toList();
    }

    @PostMapping("/{code}/usagers/{usager}/saisies")
    @ResponseStatus(HttpStatus.CREATED)
    public VueSaisie ouvrir(HttpServletRequest requete, @PathVariable String code, @PathVariable UUID usager,
                            @Valid @RequestBody DemandeOuverture demande) {
        IdentifiantUsager identifiant = new IdentifiantUsager(usager);
        return versVue(saisir.ouvrir(fournisseurContexte.depuis(requete), identifiant,
                new SaisirUnFormulaire.Ouverture(identifiant, code, demande.contexte())));
    }

    @GetMapping("/usagers/{usager}/saisies")
    public List<VueResumeSaisie> enCours(HttpServletRequest requete, @PathVariable UUID usager) {
        return saisir.enCours(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager)).stream()
                .map(saisie -> new VueResumeSaisie(saisie.identifiant(), saisie.codeFormulaire(),
                        saisie.numeroVersion(), saisie.ouverteA(), saisie.modifieeA(), saisie.reponses().size()))
                .toList();
    }

    @GetMapping("/usagers/{usager}/saisies/{saisie}")
    public VueSaisie reprendre(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable UUID saisie) {
        return versVue(saisir.reprendre(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), saisie));
    }

    /** Sauvegarde, automatique ou demandée : la saisie reste en cours, rien n'entre au dossier. */
    @PutMapping("/usagers/{usager}/saisies/{saisie}")
    public VueEnregistrement enregistrer(HttpServletRequest requete, @PathVariable UUID usager,
                                         @PathVariable UUID saisie, @Valid @RequestBody DemandeReponses demande) {
        return new VueEnregistrement(saisir.enregistrer(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(usager), saisie, reponses(demande)));
    }

    @PostMapping("/usagers/{usager}/saisies/{saisie}/finalisation")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse finaliser(HttpServletRequest requete, @PathVariable UUID usager,
                                                   @PathVariable UUID saisie,
                                                   @Valid @RequestBody DemandeReponses demande) {
        UUID fiche = saisir.finaliser(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), saisie,
                demande.reponses());
        return new EspaceUsagerController.Accuse(fiche.toString(), "Fiche enregistrée au dossier.");
    }

    @DeleteMapping("/usagers/{usager}/saisies/{saisie}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void abandonner(HttpServletRequest requete, @PathVariable UUID usager, @PathVariable UUID saisie) {
        saisir.abandonner(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager), saisie);
    }

    /** Provenance des réponses préremplies de chaque fiche, pour l'affichage des fiches remplies. */
    @GetMapping("/usagers/{usager}/provenances")
    public Map<UUID, Map<String, VueOrigine>> provenances(HttpServletRequest requete, @PathVariable UUID usager) {
        Map<UUID, Map<String, VueOrigine>> vues = new LinkedHashMap<>();
        saisir.provenancesDesFiches(fournisseurContexte.depuis(requete), new IdentifiantUsager(usager))
                .forEach((fiche, origines) -> vues.put(fiche, versVue(origines)));
        return vues;
    }

    private static Map<String, String> reponses(DemandeReponses demande) {
        return demande.reponses() == null ? Map.of() : demande.reponses();
    }

    private static VueSaisie versVue(SaisirUnFormulaire.VueSaisie vue) {
        SaisieEnCours saisie = vue.saisie();
        return new VueSaisie(saisie.identifiant(), FormulairesController.versVue(vue.version()), saisie.statut().name(),
                saisie.reponses(), versVue(saisie.origines()), saisie.contexte().orElse(null), saisie.ouverteA(),
                saisie.modifieeA(), vue.aujourdhui());
    }

    private static Map<String, VueOrigine> versVue(Map<String, OrigineDuPreremplissage> origines) {
        Map<String, VueOrigine> vues = new LinkedHashMap<>();
        origines.forEach((code, origine) -> vues.put(code, new VueOrigine(origine.source(), origine.libelle(),
                origine.valeurLue(), origine.dateDeLaDonnee())));
        return vues;
    }
}
