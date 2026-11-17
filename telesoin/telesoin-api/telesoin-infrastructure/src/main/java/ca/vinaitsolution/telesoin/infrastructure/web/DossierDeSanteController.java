package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.sante.ConsulterLaChronologie;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.sante.CategorieAllergie;
import ca.vinaitsolution.telesoin.domain.sante.Criticite;
import ca.vinaitsolution.telesoin.domain.sante.NiveauDUrgence;
import ca.vinaitsolution.telesoin.domain.sante.SignesVitaux;
import ca.vinaitsolution.telesoin.domain.sante.SourceDeLaMedication;
import ca.vinaitsolution.telesoin.domain.sante.StatutAllergie;
import ca.vinaitsolution.telesoin.domain.sante.SystemeDeCodage;
import ca.vinaitsolution.telesoin.domain.sante.TypeDeConsultation;
import ca.vinaitsolution.telesoin.domain.sante.VoieDAdministration;
import ca.vinaitsolution.telesoin.domain.sante.VoieDeTemperature;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dossier de santé d'un usager : problèmes, allergies, médication, consultations, chronologie.
 *
 * <p>Le contrôle d'accès du transport est volontairement large — les rôles qui peuvent atteindre un
 * dossier — et c'est le domaine qui tranche finement : lire, consigner, arrêter et clore n'ont pas
 * les mêmes titulaires, et un proche aidant consenti lit sans jamais écrire. Redire la règle du
 * domaine ici produirait deux vérités à maintenir, dont l'une finirait par mentir.
 */
@RestController
@RequestMapping("/api/usagers/{identifiantUsager}/sante")
@Validated
public class DossierDeSanteController {

    private final TenirLaListeDesProblemes problemes;
    private final TenirLesAllergies allergies;
    private final TenirLeProfilMedicamenteux medication;
    private final TenirLesConsultations consultations;
    private final ConsulterLaChronologie chronologie;
    private final FournisseurContexteDeSante fournisseurContexte;

    public DossierDeSanteController(TenirLaListeDesProblemes problemes, TenirLesAllergies allergies,
                                    TenirLeProfilMedicamenteux medication,
                                    TenirLesConsultations consultations,
                                    ConsulterLaChronologie chronologie,
                                    ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte fournisseur) {
        this.problemes = problemes;
        this.allergies = allergies;
        this.medication = medication;
        this.consultations = consultations;
        this.chronologie = chronologie;
        this.fournisseurContexte = fournisseur::depuis;
    }

    /** Réduction du fournisseur de contexte à ce dont ce contrôleur a besoin. */
    @FunctionalInterface
    interface FournisseurContexteDeSante {
        ContexteAutorisation depuis(HttpServletRequest requete);
    }

    // ------------------------------------------------------------------ Vue d'ensemble

    /**
     * Le dossier entier, en une réponse.
     *
     * <p>Cinq volets s'affichent ensemble : cinq requêtes produiraient cinq états de chargement
     * décalés, et l'écran clignoterait. Le dossier d'un usager tient largement dans une réponse.
     */
    public record VueDossier(List<VuesDuDossierDeSante.VueProbleme> problemes,
                             TenirLesAllergies.VoletAllergique allergies,
                             List<VuesDuDossierDeSante.VueMedication> medication,
                             List<VuesDuDossierDeSante.VueConsultation> consultations) {
    }

    @GetMapping
    public VueDossier dossier(HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        IdentifiantUsager usager = new IdentifiantUsager(identifiantUsager);
        return new VueDossier(
                problemes.consulter(contexte, usager),
                allergies.consulter(contexte, usager),
                medication.consulter(contexte, usager),
                consultations.consulter(contexte, usager));
    }

    @GetMapping("/chronologie")
    public List<ConsulterLaChronologie.Entree> chronologie(HttpServletRequest requete,
                                                            @PathVariable UUID identifiantUsager) {
        return chronologie.executer(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    // ------------------------------------------------------------------ Problèmes

    public record DemandeProbleme(
            @NotBlank(message = "Nommez le problème de santé.")
            @Size(max = 200, message = "Le libellé est trop long.")
            String libelle,

            SystemeDeCodage systemeDeCodage,

            @Size(max = 32, message = "Le code est trop long.")
            String code,

            @NotNull(message = "Indiquez la date de constatation.")
            @PastOrPresent(message = "La date de constatation ne peut pas être dans le futur.")
            Instant constateA,

            @Size(max = 2000, message = "La précision est trop longue.")
            String precision) {
    }

    public record DemandeResolution(
            @NotNull(message = "Indiquez la date de résolution.")
            @PastOrPresent(message = "La date de résolution ne peut pas être dans le futur.")
            Instant resoluA) {
    }

    public record DemandeMotif(
            @NotBlank(message = "Dites pourquoi.")
            @Size(max = 500, message = "Le motif est trop long.")
            String motif) {
    }

    @PostMapping("/problemes")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDuDossierDeSante.VueProbleme consignerUnProbleme(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @Valid @RequestBody DemandeProbleme demande) {
        return problemes.consigner(fournisseurContexte.depuis(requete),
                new TenirLaListeDesProblemes.Consignation(new IdentifiantUsager(identifiantUsager),
                        demande.libelle(), demande.systemeDeCodage(), demande.code(),
                        demande.constateA(), demande.precision()));
    }

    @PostMapping("/problemes/{identifiant}/resolution")
    public VuesDuDossierDeSante.VueProbleme resoudreUnProbleme(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @PathVariable UUID identifiant, @Valid @RequestBody DemandeResolution demande) {
        return problemes.resoudre(fournisseurContexte.depuis(requete),
                new TenirLaListeDesProblemes.Resolution(identifiant, demande.resoluA()));
    }

    @PostMapping("/problemes/{identifiant}/erreur")
    public VuesDuDossierDeSante.VueProbleme signalerUneErreur(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @PathVariable UUID identifiant, @Valid @RequestBody DemandeMotif demande) {
        return problemes.signalerUneErreur(fournisseurContexte.depuis(requete),
                new TenirLaListeDesProblemes.SignalementDErreur(identifiant, demande.motif()));
    }

    // ------------------------------------------------------------------ Allergies

    public record DemandeAllergie(
            @NotBlank(message = "Nommez la substance en cause.")
            @Size(max = 160, message = "Le nom de la substance est trop long.")
            String substance,

            @NotNull(message = "Indiquez la catégorie.")
            CategorieAllergie categorie,

            @NotNull(message = "Indiquez la criticité.")
            Criticite criticite,

            @Size(max = 1000, message = "La description de la réaction est trop longue.")
            String reaction) {
    }

    public record DemandeRevisionAllergie(
            @NotNull(message = "Indiquez si vous infirmez ou requalifiez.")
            StatutAllergie statut,

            Criticite criticite,

            @Size(max = 1000, message = "La description de la réaction est trop longue.")
            String reaction,

            @NotBlank(message = "Dites sur quoi vous vous fondez.")
            @Size(max = 500, message = "Le motif est trop long.")
            String motif) {
    }

    @PostMapping("/allergies")
    @ResponseStatus(HttpStatus.CREATED)
    public TenirLesAllergies.VoletAllergique consignerUneAllergie(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @Valid @RequestBody DemandeAllergie demande) {
        return allergies.consigner(fournisseurContexte.depuis(requete),
                new TenirLesAllergies.Consignation(new IdentifiantUsager(identifiantUsager),
                        demande.substance(), demande.categorie(), demande.criticite(),
                        demande.reaction()));
    }

    @PostMapping("/allergies/{identifiant}/revision")
    public TenirLesAllergies.VoletAllergique reviserUneAllergie(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @PathVariable UUID identifiant, @Valid @RequestBody DemandeRevisionAllergie demande) {
        return allergies.reviser(fournisseurContexte.depuis(requete),
                new TenirLesAllergies.Revision(identifiant, demande.statut(), demande.criticite(),
                        demande.reaction(), demande.motif()));
    }

    @PostMapping("/allergies/aucune-connue")
    public TenirLesAllergies.VoletAllergique declarerAucuneAllergie(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        return allergies.declarerAucuneAllergieConnue(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    // ------------------------------------------------------------------ Médication

    public record DemandeMedication(
            @Size(max = 32, message = "Le code du produit est trop long.")
            String codeProduit,

            @NotBlank(message = "Nommez le médicament.")
            @Size(max = 240, message = "La dénomination est trop longue.")
            String denomination,

            @NotBlank(message = "Inscrivez la posologie.")
            @Size(max = 240, message = "La posologie est trop longue.")
            String posologie,

            @NotNull(message = "Indiquez la voie d'administration.")
            VoieDAdministration voie,

            @NotNull(message = "Indiquez d'où vient l'information.")
            SourceDeLaMedication source,

            @Size(max = 160, message = "Le nom du prescripteur est trop long.")
            String prescripteur,

            @NotNull(message = "Indiquez la date de début.")
            @PastOrPresent(message = "La date de début ne peut pas être dans le futur.")
            Instant debutA,

            @Size(max = 500, message = "Le motif de dérogation est trop long.")
            String derogationAllergie) {
    }

    public record DemandeArret(
            @NotNull(message = "Indiquez la date d'arrêt.")
            @PastOrPresent(message = "La date d'arrêt ne peut pas être dans le futur.")
            Instant finA,

            @NotBlank(message = "Dites pourquoi le traitement est arrêté.")
            @Size(max = 500, message = "Le motif est trop long.")
            String motif) {
    }

    @GetMapping("/produits")
    public List<TenirLeProfilMedicamenteux.VueProduit> chercherUnProduit(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @RequestParam(name = "terme", required = false) String terme) {
        return medication.chercherUnProduit(fournisseurContexte.depuis(requete), terme);
    }

    @PostMapping("/medication")
    @ResponseStatus(HttpStatus.CREATED)
    public List<VuesDuDossierDeSante.VueMedication> consignerUnMedicament(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @Valid @RequestBody DemandeMedication demande) {
        return medication.consigner(fournisseurContexte.depuis(requete),
                new TenirLeProfilMedicamenteux.Consignation(
                        new IdentifiantUsager(identifiantUsager), demande.codeProduit(),
                        demande.denomination(), demande.posologie(), demande.voie(),
                        demande.source(), demande.prescripteur(), demande.debutA(),
                        demande.derogationAllergie()));
    }

    @PostMapping("/medication/{identifiant}/arret")
    public List<VuesDuDossierDeSante.VueMedication> arreterUnTraitement(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @PathVariable UUID identifiant, @Valid @RequestBody DemandeArret demande) {
        return medication.arreter(fournisseurContexte.depuis(requete),
                new TenirLeProfilMedicamenteux.Arret(identifiant, demande.finA(), demande.motif()));
    }

    // ------------------------------------------------------------------ Consultations

    public record DemandeSignesVitaux(BigDecimal temperature, VoieDeTemperature voieDeTemperature,
                                      Integer tensionSystolique, Integer tensionDiastolique,
                                      Integer frequenceCardiaque, Integer frequenceRespiratoire,
                                      Integer saturation, BigDecimal glycemie, BigDecimal poids) {

        SignesVitaux versDomaine() {
            return new SignesVitaux(temperature, voieDeTemperature, tensionSystolique,
                    tensionDiastolique, frequenceCardiaque, frequenceRespiratoire, saturation,
                    glycemie, poids);
        }
    }

    public record DemandeConsultation(
            @NotNull(message = "Indiquez le type de consultation.")
            TypeDeConsultation type,

            @NotBlank(message = "Indiquez le motif de la consultation.")
            @Size(max = 500, message = "Le motif est trop long.")
            String motif,

            @NotNull(message = "Indiquez la date de réalisation.")
            @PastOrPresent(message = "La date de réalisation ne peut pas être dans le futur.")
            Instant realiseeA,

            DemandeSignesVitaux signesVitaux,

            @Size(max = 64, message = "Le code du référentiel est trop long.")
            String referentielCode,

            @Size(max = 256, message = "Le titre du référentiel est trop long.")
            String referentielTitre,

            Integer referentielVersion,

            UUID consultationRectifiee) {
    }

    public record DemandeCloture(
            @NotBlank(message = "Énoncez le constat.")
            @Size(max = 4000, message = "Le constat est trop long.")
            String constat,

            @NotNull(message = "Indiquez le niveau d'urgence retenu.")
            NiveauDUrgence niveauDUrgence,

            @Size(max = 1000, message = "La suite décidée est trop longue.")
            String suite) {
    }

    @PostMapping("/consultations")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDuDossierDeSante.VueConsultation consignerUneConsultation(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @Valid @RequestBody DemandeConsultation demande) {
        return consultations.consigner(fournisseurContexte.depuis(requete),
                new TenirLesConsultations.Consignation(new IdentifiantUsager(identifiantUsager),
                        demande.type(), demande.motif(), demande.realiseeA(),
                        demande.signesVitaux() == null ? SignesVitaux.aucun()
                                : demande.signesVitaux().versDomaine(),
                        demande.referentielCode(), demande.referentielTitre(),
                        demande.referentielVersion(), demande.consultationRectifiee()));
    }

    @PostMapping("/consultations/{identifiant}/cloture")
    public VuesDuDossierDeSante.VueConsultation cloreUneConsultation(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager,
            @PathVariable UUID identifiant, @Valid @RequestBody DemandeCloture demande) {
        return consultations.clore(fournisseurContexte.depuis(requete),
                new TenirLesConsultations.Cloture(identifiant, demande.constat(),
                        demande.niveauDUrgence(), demande.suite()));
    }
}
