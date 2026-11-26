package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.questionnaire.RemplirUnFormulaire;
import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.FormulairesDeTerrain;
import ca.vinaitsolution.telesoin.application.tournee.SaisieDeFormulaire;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ChoixDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ConditionDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.QuestionDeTournee;
import java.time.Instant;
import java.util.List;

/**
 * Les formulaires de la tournée (critères 4.9 et 6.8, ADR-0118), branchés sur les cas d'utilisation du module des
 * questionnaires : applicabilité, champ d'exercice et moteur sont les siens. Ce qui se remplit hors ligne, dates et choix
 * multiples compris, est décidé par le domaine ({@link VersionQuestionnaire#seRemplitHorsLigne()}, ADR-0129).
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
                version.seRemplitHorsLigne(),
                version.questions().stream().map(AdaptateursDesFormulairesDeTerrain::question).toList());
    }

    private static QuestionDeTournee question(Question question) {
        return new QuestionDeTournee(question.code(), question.libelle(), question.texteDAide().orElse(null),
                question.type().name(), question.obligatoire(),
                question.choix().stream().map(choix -> new ChoixDeTournee(choix.code(), choix.libelle())).toList(),
                question.conditionEventuelle().map(condition -> new ConditionDeTournee(condition.codeQuestion(),
                        condition.valeursAttendues().stream().sorted().toList())).orElse(null));
    }
}
