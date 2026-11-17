package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.identite.DepotQuestionsDeRecuperation;
import ca.vinaitsolution.telesoin.domain.identite.QuestionsDeRecuperation;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA des questions de récupération. */
@Repository
public class DepotQuestionsDeRecuperationJpa implements DepotQuestionsDeRecuperation {

    private final Repositories.RecuperationParQuestionsRepository recuperations;

    public DepotQuestionsDeRecuperationJpa(
            Repositories.RecuperationParQuestionsRepository recuperations) {
        this.recuperations = recuperations;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<QuestionsDeRecuperation> parCompte(String identifiantCompte) {
        return recuperations.findById(identifiantCompte == null ? "" : identifiantCompte)
                .map(DepotQuestionsDeRecuperationJpa::versDomaine);
    }

    @Override
    @Transactional
    public void enregistrer(QuestionsDeRecuperation questions) {
        /*
         * Les questions sont réécrites en bloc, jamais fusionnées.
         *
         * Redéfinir ses questions veut dire remplacer les précédentes : une fusion laisserait
         * subsister une ancienne question dont la personne croit s'être débarrassée — et dont
         * elle ne se rappelle plus la réponse.
         */
        recuperations.deleteById(questions.identifiantCompte());
        recuperations.flush();

        List<RecuperationParQuestionsJpa.QuestionEmbarquee> lignes = questions.questions().stream()
                .map(question -> new RecuperationParQuestionsJpa.QuestionEmbarquee(
                        question.enonce(), question.empreinteDeLaReponse()))
                .toList();

        recuperations.save(new RecuperationParQuestionsJpa(questions.identifiantCompte(),
                questions.echecsConsecutifs(), questions.verrouilleJusqua(), lignes));
    }

    @Override
    @Transactional
    public void retirer(String identifiantCompte) {
        recuperations.deleteById(identifiantCompte);
    }

    private static QuestionsDeRecuperation versDomaine(RecuperationParQuestionsJpa ligne) {
        return QuestionsDeRecuperation.reconstituer(ligne.compte(),
                ligne.questions().stream()
                        .map(question -> new QuestionsDeRecuperation.Question(question.enonce(),
                                question.empreinteReponse()))
                        .toList(),
                ligne.echecsConsecutifs(), ligne.verrouilleJusqua());
    }
}
