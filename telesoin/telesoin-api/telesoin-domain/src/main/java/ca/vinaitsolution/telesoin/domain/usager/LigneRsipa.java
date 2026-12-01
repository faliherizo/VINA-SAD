package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Une ligne d'un fichier du RSIPA, lue (ADR-0177) : l'évaluation qu'elle porte, ou le motif de son rejet.
 *
 * @param numero le numéro de la ligne dans le fichier, l'en-tête compris, tel que la personne le voit dans son tableur
 */
public record LigneRsipa(int numero, Optional<EvaluationRsipaLue> evaluation, Optional<MotifRsipa> rejet) {

    public LigneRsipa {
        evaluation = evaluation == null ? Optional.empty() : evaluation;
        rejet = rejet == null ? Optional.empty() : rejet;
        if (numero < 2 || evaluation.isPresent() == rejet.isPresent()
                || rejet.filter(motif -> !motif.estUnRejet()).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.usager.ligne-rsipa-lue-ou-rejetee",
                    "Une ligne du fichier, après l'en-tête, porte une évaluation ou le motif de son rejet.");
        }
    }

    static LigneRsipa lue(int numero, EvaluationRsipaLue evaluation) {
        return new LigneRsipa(numero, Optional.of(evaluation), Optional.empty());
    }

    static LigneRsipa rejetee(int numero, MotifRsipa motif) {
        return new LigneRsipa(numero, Optional.empty(), Optional.of(motif));
    }
}
