package ca.vinaitsolution.telesoin.application.questionnaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.BrouillonQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRedactionQuestionnaires;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluateurDeFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluationDuFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Structure d'un formulaire enrichi et son essai en bac à sable (critères 4.3 et 4.10, ADR-0032).
 *
 * <p>L'<strong>essai</strong> construit la version que la publication produirait — avec toutes ses
 * vérifications de structure — et y évalue une saisie d'exemple, sans rien enregistrer : ni version,
 * ni fiche, ni lecture du dossier d'un usager réel. C'est le « tester » du critère 4.10 : on voit les
 * questions posées, les valeurs calculées et les validations déclenchées avant de publier.
 */
public class StructurerUnFormulaire {


    private final DepotRedactionQuestionnaires depot;
    private final CatalogueDesSourcesDuDossier sources;
    private final CalendrierDesEtablissements calendrier;
    private final Clock horloge;

    public StructurerUnFormulaire(DepotRedactionQuestionnaires depot, CatalogueDesSourcesDuDossier sources,
                                  CalendrierDesEtablissements calendrier, Clock horloge) {
        this.depot = depot;
        this.sources = sources;
        this.calendrier = calendrier;
        this.horloge = horloge;
    }

    /** Ce que l'essai montre : la version telle qu'elle serait publiée, et l'évaluation de la saisie. */
    public record Essai(VersionQuestionnaire version, EvaluationDuFormulaire evaluation, LocalDate aujourdhui) {
    }

    /** Fixe les sections et les validations croisées du brouillon. */
    @Journalise(ActeJournalise.CONFIGURER_QUESTIONNAIRE)
    public void structurer(ContexteAutorisation contexte, String code, List<Section> sections,
                           List<ValidationCroisee> validations) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        BrouillonQuestionnaire brouillon = charger(contexte, code);
        brouillon.structurer(sections, validations, contexte.identifiantUtilisateur(), horloge.instant());
        depot.enregistrerBrouillon(brouillon);
    }

    /** Sources du dossier qu'un champ peut nommer (critère 4.4). */
    @Journalise(ActeJournalise.CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE)
    public List<SourcesDuDossier.SourceDeclaree> sources(ContexteAutorisation contexte) {
        contexte.exigerPermission("questionnaires.questionnaires.consulter", Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_ADMINISTRATION);
        return sources.declarees();
    }

    /**
     * Essaie le brouillon sur une saisie d'exemple. Une structure fautive est refusée avec le même
     * message que la publication; une saisie incomplète ne l'est pas : ses anomalies sont le résultat.
     */
    @Journalise(ActeJournalise.CONSULTER_LA_CONCEPTION_D_UN_FORMULAIRE)
    public Essai essayer(ContexteAutorisation contexte, String code, Map<String, String> reponses) {
        contexte.exigerPermission("questionnaires.questionnaires.configurer", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);
        BrouillonQuestionnaire brouillon = charger(contexte, code);
        sources.exigerConnues(brouillon.questions());
        VersionQuestionnaire version = brouillon.publier(depot.prochainNumeroDeVersion(contexte, code),
                horloge.instant());
        LocalDate aujourdhui = calendrier.aujourdHui(contexte.etablissement());
        return new Essai(version, EvaluateurDeFormulaire.evaluer(version, reponses, aujourdhui), aujourdhui);
    }

    private BrouillonQuestionnaire charger(ContexteAutorisation contexte, String code) {
        return depot.brouillon(contexte, code)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.questionnaire.questionnaire-introuvable",
                        "Questionnaire introuvable : {{code}}",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
    }
}
