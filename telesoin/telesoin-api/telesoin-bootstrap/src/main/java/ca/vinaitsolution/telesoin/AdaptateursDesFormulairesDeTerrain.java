package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.OrigineDuPreremplissage;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValeurDuDossierEmportee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ChoixDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ConditionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.QuestionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.SectionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ValidationDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.PreremplissageDeTournee;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Les formulaires de la tournée (critères 4.9 et 6.8, ADR-0118), branchés sur les cas d'utilisation du module des
 * questionnaires : applicabilité, champ d'exercice et moteur sont les siens. Ce qui se remplit hors ligne — calculs,
 * sections répétées, conditions et validations croisées compris — est décidé par le domaine
 * ({@link VersionQuestionnaire#seRemplitHorsLigne()}, ADR-0129, ADR-0140); la définition part avec ses expressions,
 * que l'appareil évalue dans la version du langage portée par le paquet. Les valeurs du dossier qui préremplissent ses
 * questions partent à côté, par usager, lues par le module des questionnaires sous les droits de l'intervenante et
 * journalisées (ADR-0143); au rejeu, celles que la saisie a reprises reviennent pour être comparées.
 */
final class AdaptateursDesFormulairesDeTerrain implements FormulairesDeTerrain {

    private final SaisirUnFormulaire saisir;
    private final RemplirUnFormulaire remplir;

    AdaptateursDesFormulairesDeTerrain(SaisirUnFormulaire saisir, RemplirUnFormulaire remplir) {
        this.saisir = saisir;
        this.remplir = remplir;
    }

    @Override
    public List<FormulaireDeTournee> applicables(ContexteAutorisation contexte, IdentifiantUsager usager) {
        try {
            return saisir.applicables(contexte, usager, null).stream()
                    .map(AdaptateursDesFormulairesDeTerrain::formulaire).toList();
        } catch (AccesRefuse sansFormulaires) {
            // Sans le droit d'en remplir, la tournée s'emporte sans formulaire.
            return List.of();
        }
    }

    @Override
    public List<PreremplissageDeTournee> preremplissages(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                         List<FormulaireDeTournee> emportes, Instant lueA) {
        Map<String, Integer> versions = new LinkedHashMap<>();
        emportes.forEach(formulaire -> versions.put(formulaire.code(), formulaire.numeroVersion()));
        return saisir.preremplirLaTournee(contexte, usager, versions, lueA).entrySet().stream()
                .flatMap(formulaire -> formulaire.getValue().entrySet().stream()
                        .map(question -> preremplissage(formulaire.getKey(), question.getKey(), question.getValue(),
                                lueA)))
                .toList();
    }

    private static PreremplissageDeTournee preremplissage(String formulaire, String question,
                                                          OrigineDuPreremplissage origine, Instant lueA) {
        return new PreremplissageDeTournee(formulaire, question, origine.libelle(), origine.valeurLue(), lueA);
    }

    @Override
    public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                        Instant rempliA) {
        Map<String, ValeurDuDossierEmportee> dossier = saisie.preremplissages().entrySet().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, emportee -> new ValeurDuDossierEmportee(
                        emportee.getValue().valeur(), emportee.getValue().lueA())));
        remplir.remplir(contexte, new RemplirUnFormulaire.Commande(usager, saisie.code(), saisie.reponses(),
                new RemplirUnFormulaire.HorsLigne(saisie.numeroVersion(), rempliA, dossier)));
    }

    static FormulaireDeTournee formulaire(VersionQuestionnaire version) {
        return new FormulaireDeTournee(version.code(), version.numeroVersion(), version.titre(),
                version.seRemplitHorsLigne(), version.versionDuLangageExigee(),
                version.questions().stream().map(AdaptateursDesFormulairesDeTerrain::question).toList(),
                version.sections().stream().map(section -> new SectionDeTournee(section.code(), section.libelle(),
                        section.repetable(), section.maximum())).toList(),
                version.validations().stream().map(validation -> new ValidationDeTournee(validation.code(),
                        validation.expression().source(), validation.message(), validation.codeQuestion())).toList());
    }

    private static QuestionDeTournee question(Question question) {
        ProprietesDuChamp proprietes = question.proprietes();
        return new QuestionDeTournee(question.code(), question.libelle(), question.texteDAide().orElse(null),
                question.type().name(), question.obligatoire(),
                question.choix().stream().map(choix -> new ChoixDeTournee(choix.code(), choix.libelle())).toList(),
                question.conditionEventuelle().map(condition -> new ConditionDeTournee(condition.codeQuestion(),
                        condition.valeursAttendues().stream().sorted().toList())).orElse(null),
                proprietes.section(), proprietes.afficherSiEventuel().map(Expression::source).orElse(null),
                proprietes.calculEventuel().map(Expression::source).orElse(null));
    }
}
