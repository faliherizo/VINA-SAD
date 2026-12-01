package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDEvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.ScoreSmaf;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Les évaluations du RSIPA versées au dossier de l'usager (addenda 1, Q13; critères 3.2 et 4.4; ADR-0177), chacune
 * avec sa provenance — le RSIPA, le fichier, la ligne, la version du format, qui l'a importée et quand —, sous les
 * droits de la fiche (ADR-0026).
 */
public class ConsulterLesEvaluationsRsipa {

    private final DepotUsagers usagers;
    private final DepotEvaluationsRsipa evaluations;

    public ConsulterLesEvaluationsRsipa(DepotUsagers usagers, DepotEvaluationsRsipa evaluations) {
        this.usagers = usagers;
        this.evaluations = evaluations;
    }

    /** D'où vient l'évaluation. */
    public record Provenance(String source, String nomDuFichier, String empreinteDuFichier, int ligne,
                             int versionDuFormat, String importePar, Instant importeLe) {
    }

    /** Une évaluation, telle que le RSIPA l'a calculée. */
    public record VueEvaluation(String identifiant, LocalDate evalueeLe, int profil, BigDecimal score, String type,
                                String numero, String sommaire, Provenance provenance) {
    }

    /**
     * @param evaluations la plus récemment évaluée d'abord : la première fait foi
     */
    public record VueEvaluationsRsipa(String usager, List<VueEvaluation> evaluations) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_EVALUATIONS_RSIPA)
    public VueEvaluationsRsipa consulter(ContexteAutorisation contexte, IdentifiantUsager usager) {
        contexte.exigerPermission(GererLesHeuresAutorisees.CONSULTER, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_PILOTAGE);
        if (usagers.parIdentifiant(contexte, usager).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.usager.aucune-fiche-usager",
                    "Aucune fiche pour cet usager.");
        }
        return new VueEvaluationsRsipa(usager.toString(), evaluations.deLUsager(contexte, usager).stream()
                .map(ConsulterLesEvaluationsRsipa::vue).toList());
    }

    private static VueEvaluation vue(EvaluationRsipa evaluation) {
        ContenuDEvaluationRsipa contenu = evaluation.contenu();
        EvaluationRsipa.Provenance provenance = evaluation.provenance();
        EvaluationRsipa.Origine origine = provenance.origine();
        return new VueEvaluation(evaluation.identifiant().toString(), contenu.evalueeLe(), contenu.profil().rang(),
                contenu.score().map(ScoreSmaf::valeur).orElse(null), contenu.precisions().type().orElse(null),
                contenu.precisions().numero().orElse(null), contenu.precisions().sommaire().orElse(null),
                new Provenance(EvaluationRsipa.SOURCE, origine.nomDuFichier(), origine.empreinteDuFichier(),
                        origine.ligne(), origine.versionDuFormat(), provenance.importePar(), provenance.importeLe()));
    }
}
