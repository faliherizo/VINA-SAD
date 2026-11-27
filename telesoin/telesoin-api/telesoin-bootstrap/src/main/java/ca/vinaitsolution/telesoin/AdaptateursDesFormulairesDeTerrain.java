package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ChoixDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ConditionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.QuestionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.SectionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ValidationDeTournee;
import java.time.Instant;
import java.util.List;

/**
 * Les formulaires de la tournée (critères 4.9 et 6.8, ADR-0118), branchés sur les cas d'utilisation du module des
 * questionnaires : applicabilité, champ d'exercice et moteur sont les siens. Ce qui se remplit hors ligne — calculs,
 * sections répétées, conditions et validations croisées compris — est décidé par le domaine
 * ({@link VersionQuestionnaire#seRemplitHorsLigne()}, ADR-0129, ADR-0140); la définition part avec ses expressions,
 * que l'appareil évalue dans la version du langage portée par le paquet.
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
    public void remplir(ContexteAutorisation contexte, IdentifiantUsager usager, SaisieDeFormulaire saisie,
                        Instant rempliA) {
        remplir.remplir(contexte, new RemplirUnFormulaire.Commande(usager, saisie.code(), saisie.reponses(),
                new RemplirUnFormulaire.HorsLigne(saisie.numeroVersion(), rempliA)));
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
