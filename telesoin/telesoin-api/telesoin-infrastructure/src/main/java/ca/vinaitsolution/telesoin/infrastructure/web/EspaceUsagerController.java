package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.espaceusager.ConsulterEspaceUsager;
import ca.vinaitsolution.telesoin.application.espaceusager.ConsulterMesAcces;
import ca.vinaitsolution.telesoin.application.espaceusager.RepondreAuQuestionnaire;
import ca.vinaitsolution.telesoin.application.espaceusager.SaisirMesureParUsager;
import ca.vinaitsolution.telesoin.application.interpretation.ConsulterLesSyntheses;
import ca.vinaitsolution.telesoin.application.interpretation.GererLeConsentementALAide;
import ca.vinaitsolution.telesoin.application.sante.TenirLaListeDesProblemes;
import ca.vinaitsolution.telesoin.application.sante.TenirLeProfilMedicamenteux;
import ca.vinaitsolution.telesoin.application.sante.TenirLesAllergies;
import ca.vinaitsolution.telesoin.application.sante.TenirLesConsultations;
import ca.vinaitsolution.telesoin.application.sante.VuesDuDossierDeSante;
import ca.vinaitsolution.telesoin.application.interpretation.InterpreterLeDossier;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Espace de l'usager : ce qu'il doit faire aujourd'hui, la saisie de ses mesures et ses
 * questionnaires.
 *
 * <p>Ce contrôleur sert aussi bien l'usager lui-même qu'un proche aidant ou le personnel d'un milieu
 * de vie ; c'est le domaine qui tranche, à partir des consentements en base. Le mode de collecte
 * n'est jamais reçu du client : il est déduit du rôle côté serveur, faute de quoi une saisie
 * pourrait se faire passer pour une mesure d'appareil.
 */
@RestController
@RequestMapping("/api/espace-usager")
@Validated
public class EspaceUsagerController {

    private final ConsulterEspaceUsager consulterEspaceUsager;
    private final SaisirMesureParUsager saisirMesureParUsager;
    private final RepondreAuQuestionnaire repondreAuQuestionnaire;
    private final ConsulterMesAcces consulterMesAcces;
    private final InterpreterLeDossier interpreterLeDossier;
    private final ConsulterLesSyntheses consulterLesSyntheses;
    private final GererLeConsentementALAide gererLeConsentement;
    private final TenirLaListeDesProblemes problemes;
    private final TenirLesAllergies allergies;
    private final TenirLeProfilMedicamenteux medication;
    private final TenirLesConsultations consultations;
    private final FournisseurContexte fournisseurContexte;

    public EspaceUsagerController(ConsulterEspaceUsager consulterEspaceUsager,
                                  SaisirMesureParUsager saisirMesureParUsager,
                                  RepondreAuQuestionnaire repondreAuQuestionnaire,
                                  ConsulterMesAcces consulterMesAcces,
                                  InterpreterLeDossier interpreterLeDossier,
                                  ConsulterLesSyntheses consulterLesSyntheses,
                                  GererLeConsentementALAide gererLeConsentement,
                                  TenirLaListeDesProblemes problemes, TenirLesAllergies allergies,
                                  TenirLeProfilMedicamenteux medication,
                                  TenirLesConsultations consultations,
                                  FournisseurContexte fournisseurContexte) {
        this.consulterEspaceUsager = consulterEspaceUsager;
        this.saisirMesureParUsager = saisirMesureParUsager;
        this.repondreAuQuestionnaire = repondreAuQuestionnaire;
        this.consulterMesAcces = consulterMesAcces;
        this.interpreterLeDossier = interpreterLeDossier;
        this.consulterLesSyntheses = consulterLesSyntheses;
        this.gererLeConsentement = gererLeConsentement;
        this.problemes = problemes;
        this.allergies = allergies;
        this.medication = medication;
        this.consultations = consultations;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeSaisie(
            @NotNull(message = "Indiquez ce que vous mesurez.")
            Parametre parametre,

            @NotNull(message = "Inscrivez une valeur.")
            @Positive(message = "La valeur doit être supérieure à zéro.")
            BigDecimal valeur,

            @PastOrPresent(message = "L'heure indiquée ne peut pas être dans le futur.")
            Instant priseA) {
    }

    public record DemandeReponses(
            @NotEmpty(message = "Aucune réponse n'a été transmise.")
            @Size(max = 50, message = "Un questionnaire ne peut pas comporter plus de 50 réponses.")
            Map<String, @Size(max = 1024, message = "Une réponse est trop longue.") String> reponses) {
    }

    public record Accuse(String identifiant, String message) {
    }

    public record DemandeConsentement(boolean accorde, boolean autoriseLeRedacteurDistant,
                                      @Size(max = 512, message = "La note est trop longue.")
                                      String note) {
    }

    /**
     * Personnes auxquelles un proche aidant ou un milieu de vie a accès.
     *
     * <p>Sans cette liste, ces profils devaient connaître l'adresse d'un dossier pour l'ouvrir —
     * un accès réel mais inutilisable.
     */
    @GetMapping("/mes-acces")
    public List<ConsulterMesAcces.UsagerAccessible> mesAcces(HttpServletRequest requete) {
        return consulterMesAcces.executer(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/{identifiantUsager}")
    public ConsulterEspaceUsager.Espace espace(HttpServletRequest requete,
                                               @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulterEspaceUsager.executer(contexte, new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/{identifiantUsager}/mesures")
    @ResponseStatus(HttpStatus.CREATED)
    public Accuse saisirUneMesure(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                                  @Valid @RequestBody DemandeSaisie demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);

        var resultat = saisirMesureParUsager.executer(contexte, new SaisirMesureParUsager.Commande(
                new IdentifiantUsager(identifiantUsager), demande.parametre(), demande.valeur(),
                demande.priseA()));

        return new Accuse(resultat.identifiantMesure().toString(), "Mesure enregistrée. Merci.");
    }

    @PostMapping("/{identifiantUsager}/questionnaires/{codeQuestionnaire}")
    @ResponseStatus(HttpStatus.CREATED)
    public Accuse repondre(HttpServletRequest requete, @PathVariable UUID identifiantUsager,
                           @PathVariable String codeQuestionnaire,
                           @Valid @RequestBody DemandeReponses demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);

        UUID identifiant = repondreAuQuestionnaire.executer(contexte,
                new RepondreAuQuestionnaire.Commande(new IdentifiantUsager(identifiantUsager),
                        codeQuestionnaire, demande.reponses()));

        return new Accuse(identifiant.toString(), "Questionnaire transmis. Merci.");
    }

    /**
     * Demande le rapport de santé qui suit un questionnaire.
     *
     * <p>Appel <strong>distinct</strong> de la soumission, et non greffé dessus : rédiger prend du
     * temps, et faire attendre une personne devant un questionnaire déjà rempli lui donnerait à
     * croire que sa réponse n'est pas passée. Elle est enregistrée d'abord, lue ensuite.
     *
     * <p>La réponse ne contient pas le rapport. L'usager ne le verra qu'après relecture par son
     * équipe de soins — c'est la règle du domaine, et elle vaut mieux qu'une nuit d'inquiétude
     * devant une phrase que personne ne peut encore expliquer.
     */
    @PostMapping("/{identifiantUsager}/rapport-de-sante")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Accuse demanderMonRapport(HttpServletRequest requete,
                                     @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        SyntheseClinique synthese = interpreterLeDossier.executer(contexte,
                new InterpreterLeDossier.Commande(new IdentifiantUsager(identifiantUsager),
                        SyntheseClinique.Declencheur.QUESTIONNAIRE_REPONDU, 0));
        return new Accuse(synthese.identifiant().toString(),
                "Votre rapport a été transmis à votre équipe de soins. Il vous sera présenté ici "
                        + "après relecture.");
    }

    /** Rapports déjà relus par l'équipe de soins — les seuls que l'usager peut voir. */
    @GetMapping("/{identifiantUsager}/rapport-de-sante")
    public List<ConsulterLesSyntheses.VueExtrait> mesRapports(HttpServletRequest requete,
                                                              @PathVariable UUID identifiantUsager) {
        return consulterLesSyntheses.pourLUsager(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager), null);
    }

    /**
     * Décision de la personne sur l'aide automatisée, depuis son propre espace.
     *
     * <p>Elle la consulte et la change quand elle veut. C'est ce qui distingue un consentement d'une
     * case cochée une fois à l'inscription : il reste sous la main de qui l'a donné.
     */
    @GetMapping("/{identifiantUsager}/consentement-aide")
    public GererLeConsentementALAide.Decision monConsentement(HttpServletRequest requete,
                                                               @PathVariable UUID identifiantUsager) {
        return gererLeConsentement.consulter(fournisseurContexte.depuis(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    /**
     * « Ma santé » — la même matière que le dossier professionnel, en lecture seule.
     *
     * <p>Aucune adresse d'écriture n'existe ici, et ce n'est pas une omission : le téléphone d'une
     * personne suivie n'est pas le lieu où l'on consigne un diagnostic. Un proche aidant consenti à
     * la consultation voit la même chose ; le domaine tranche à partir des consentements en base.
     */
    @GetMapping("/{identifiantUsager}/sante")
    public MaSante maSante(HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        IdentifiantUsager usager = new IdentifiantUsager(identifiantUsager);
        return new MaSante(
                problemes.consulter(contexte, usager),
                allergies.consulter(contexte, usager),
                medication.consulter(contexte, usager),
                consultations.consulter(contexte, usager));
    }

    /** Vue de « Ma santé » : les quatre volets, sans aucune action. */
    public record MaSante(List<VuesDuDossierDeSante.VueProbleme> problemes,
                          TenirLesAllergies.VoletAllergique allergies,
                          List<VuesDuDossierDeSante.VueMedication> medication,
                          List<VuesDuDossierDeSante.VueConsultation> consultations) {
    }

    @PostMapping("/{identifiantUsager}/consentement-aide")
    public GererLeConsentementALAide.Decision decider(HttpServletRequest requete,
                                                      @PathVariable UUID identifiantUsager,
                                                      @Valid @RequestBody DemandeConsentement demande) {
        return gererLeConsentement.decider(fournisseurContexte.depuis(requete),
                new GererLeConsentementALAide.Commande(new IdentifiantUsager(identifiantUsager),
                        demande.accorde(), demande.autoriseLeRedacteurDistant(), demande.note()));
    }
}
