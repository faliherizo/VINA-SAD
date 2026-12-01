package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.protocole.PublierProtocole;
import ca.vinaitsolution.telesoin.application.protocole.RedigerProtocole;
import ca.vinaitsolution.telesoin.application.protocole.SimulerProtocole;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.BrouillonProtocole;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.ParametreSuivi;
import ca.vinaitsolution.telesoin.domain.protocole.RegleAlerte;
import ca.vinaitsolution.telesoin.domain.protocole.Seuil;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import org.springframework.http.HttpStatus;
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
 * Édition des protocoles par un pilote clinique, sans programmation (section 10.3 de l'avis).
 *
 * <p>Trois opérations distinctes et volontairement séparées : rédiger un brouillon, le simuler sur
 * l'historique réel, puis le publier. La simulation s'intercale entre les deux parce qu'elle est ce
 * qui empêche un pilote de découvrir le lendemain qu'il a noyé son équipe d'alertes.
 */
@RestController
@RequestMapping("/api/protocoles")
public class ProtocoleController {

    private final RedigerProtocole redigerProtocole;
    private final PublierProtocole publierProtocole;
    private final SimulerProtocole simulerProtocole;
    private final FournisseurContexte fournisseurContexte;

    public ProtocoleController(RedigerProtocole redigerProtocole, PublierProtocole publierProtocole,
                               SimulerProtocole simulerProtocole,
                               FournisseurContexte fournisseurContexte) {
        this.redigerProtocole = redigerProtocole;
        this.publierProtocole = publierProtocole;
        this.simulerProtocole = simulerProtocole;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeCreation(@NotBlank String code, @NotBlank String libelle) {
    }

    public record ParametreSaisi(@NotNull Parametre parametre, @NotNull Integer frequenceHeures,
                                 @NotNull Integer toleranceHeures, BigDecimal seuilInferieur,
                                 BigDecimal seuilSuperieur) {
    }

    public record RegleSaisie(@NotBlank String code, @NotBlank String type,
                              @NotNull Parametre parametre, @NotNull NiveauAlerte niveau,
                              BigDecimal deltaDeclencheur, Integer fenetreJours,
                              Integer occurrencesConsecutives,
                              String codeQuestionnaire, String codeQuestion,
                              List<String> reponsesDeclenchantes, Integer fenetreHeures,
                              Boolean exigeMesureHorsSeuil) {
    }

    public record DemandeRedaction(@NotBlank String libelle, List<ParametreSaisi> parametres,
                                   List<RegleSaisie> regles, List<String> questionnaires) {
    }

    public record VueBrouillon(String code, String libelle, String modifiePar, String modifieA,
                               List<ParametreSaisi> parametres, List<RegleSaisie> regles,
                               List<String> questionnaires) {
    }

    @GetMapping
    public Page<VueBrouillon> lister(HttpServletRequest requete,
                                     @RequestParam(required = false) Integer page,
                                     @RequestParam(required = false) Integer taille) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return redigerProtocole.lister(contexte, Pagination.de(page, taille))
                .transformer(ProtocoleController::versVue);
    }

    @GetMapping("/{code}")
    public VueBrouillon consulter(HttpServletRequest requete, @PathVariable String code) {
        return versVue(redigerProtocole.consulter(fournisseurContexte.depuis(requete), code));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse creer(HttpServletRequest requete,
                                               @Valid @RequestBody DemandeCreation demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        String code = redigerProtocole.creer(contexte,
                new RedigerProtocole.CommandeCreation(demande.code(), demande.libelle()));
        return new EspaceUsagerController.Accuse(code, "Brouillon créé.");
    }

    @PutMapping("/{code}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enregistrer(HttpServletRequest requete, @PathVariable String code,
                            @Valid @RequestBody DemandeRedaction demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);

        redigerProtocole.enregistrer(contexte, new RedigerProtocole.CommandeRedaction(
                code, demande.libelle(),
                demande.parametres() == null ? List.of()
                        : demande.parametres().stream().map(ProtocoleController::versParametre).toList(),
                demande.regles() == null ? List.of()
                        : demande.regles().stream().map(ProtocoleController::versRegle).toList(),
                demande.questionnaires()));
    }

    /** Rejoue le brouillon sur l'historique réel : aucune alerte n'est produite. */
    @GetMapping("/{code}/simulation")
    public SimulerProtocole.Apercu simuler(HttpServletRequest requete, @PathVariable String code,
                                           @RequestParam(required = false) Integer jours) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return simulerProtocole.executer(contexte, code,
                jours == null ? null : Duration.ofDays(jours));
    }

    @PostMapping("/{code}/publication")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse publier(HttpServletRequest requete, @PathVariable String code) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        int numero = publierProtocole.executer(contexte, code);
        return new EspaceUsagerController.Accuse(String.valueOf(numero),
                "Version %d publiée. Les usagers déjà inscrits restent sur leur version."
                        .formatted(numero));
    }

    @GetMapping("/{code}/versions")
    public List<VersionResumee> versions(HttpServletRequest requete, @PathVariable String code) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return publierProtocole.versions(contexte, code).stream()
                .map(version -> new VersionResumee(version.numeroVersion(), version.libelle(),
                        version.publieeA().toString(), version.publieePar(),
                        version.parametres().size(), version.regles().size()))
                .toList();
    }

    public record VersionResumee(int numeroVersion, String libelle, String publieeA, String publieePar,
                                 int nombreDeParametres, int nombreDeRegles) {
    }

    // ------------------------------------------------------------------ Traductions

    private static ParametreSuivi versParametre(ParametreSaisi saisi) {
        Seuil seuil = saisi.seuilInferieur() == null && saisi.seuilSuperieur() == null
                ? null
                : new Seuil(saisi.seuilInferieur(), saisi.seuilSuperieur());

        return new ParametreSuivi(saisi.parametre(), Duration.ofHours(saisi.frequenceHeures()),
                Duration.ofHours(saisi.toleranceHeures()), seuil);
    }

    private static RegleAlerte versRegle(RegleSaisie saisie) {
        return switch (saisie.type()) {
            case "HORS_SEUIL" -> new RegleAlerte.HorsSeuil(saisie.code(), saisie.parametre(),
                    saisie.niveau());
            case "VARIATION_SUR_FENETRE" -> new RegleAlerte.VariationSurFenetre(saisie.code(),
                    saisie.parametre(), saisie.niveau(), saisie.deltaDeclencheur(),
                    Duration.ofDays(saisie.fenetreJours() == null ? 0 : saisie.fenetreJours()));
            case "ABSENCE_DE_MESURE" -> new RegleAlerte.AbsenceDeMesure(saisie.code(),
                    saisie.parametre(), saisie.niveau(),
                    saisie.occurrencesConsecutives() == null ? 0 : saisie.occurrencesConsecutives());
            case "SUR_REPONSE" -> new RegleAlerte.ReponseAuQuestionnaire(saisie.code(),
                    saisie.parametre(), saisie.niveau(), saisie.codeQuestionnaire(),
                    saisie.codeQuestion(),
                    saisie.reponsesDeclenchantes() == null
                            ? java.util.Set.of()
                            : new java.util.LinkedHashSet<>(saisie.reponsesDeclenchantes()),
                    Duration.ofHours(saisie.fenetreHeures() == null ? 0 : saisie.fenetreHeures()),
                    Boolean.TRUE.equals(saisie.exigeMesureHorsSeuil()));
            default -> throw new RegleMetierViolee("refus.infrastructure.web.type-regle-inconnu",
                    "Type de règle inconnu : « {{saisie}} ».",
                    ParametreDeRefus.texte("saisie", String.valueOf(saisie.type())));
        };
    }

    private static VueBrouillon versVue(BrouillonProtocole brouillon) {
        return new VueBrouillon(
                brouillon.code(),
                brouillon.libelle(),
                brouillon.modifiePar(),
                brouillon.modifieA() == null ? null : brouillon.modifieA().toString(),
                brouillon.parametres().stream()
                        .map(parametre -> new ParametreSaisi(
                                parametre.parametre(),
                                (int) parametre.frequence().toHours(),
                                (int) parametre.tolerance().toHours(),
                                parametre.seuilEventuel().map(Seuil::borneInferieure).orElse(null),
                                parametre.seuilEventuel().map(Seuil::borneSuperieure).orElse(null)))
                        .toList(),
                brouillon.regles().stream().map(ProtocoleController::versRegleSaisie).toList(),
                brouillon.questionnaires());
    }

    private static RegleSaisie versRegleSaisie(RegleAlerte regle) {
        return switch (regle) {
            case RegleAlerte.HorsSeuil horsSeuil -> new RegleSaisie(horsSeuil.code(), "HORS_SEUIL",
                    horsSeuil.parametre(), horsSeuil.niveau(), null, null, null,
                    null, null, null, null, null);
            case RegleAlerte.VariationSurFenetre variation -> new RegleSaisie(variation.code(),
                    "VARIATION_SUR_FENETRE", variation.parametre(), variation.niveau(),
                    variation.deltaDeclencheur(), (int) variation.fenetre().toDays(), null,
                    null, null, null, null, null);
            case RegleAlerte.AbsenceDeMesure absence -> new RegleSaisie(absence.code(),
                    "ABSENCE_DE_MESURE", absence.parametre(), absence.niveau(), null, null,
                    absence.occurrencesConsecutives(), null, null, null, null, null);
            case RegleAlerte.ReponseAuQuestionnaire surReponse -> new RegleSaisie(surReponse.code(),
                    "SUR_REPONSE", surReponse.parametre(), surReponse.niveau(), null, null, null,
                    surReponse.codeQuestionnaire(), surReponse.codeQuestion(),
                    List.copyOf(surReponse.valeursDeclenchantes()),
                    (int) surReponse.fenetre().toHours(), surReponse.exigeMesureHorsSeuil());
            case RegleAlerte.Conjonction conjonction -> new RegleSaisie(conjonction.code(),
                    "CONJONCTION", conjonction.parametre(), conjonction.niveau(), null, null, null,
                    null, null, null, null, null);
        };
    }
}
