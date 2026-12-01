package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Ce qu'il advient d'une ligne d'un fichier du RSIPA (ADR-0177) : versée à un usager, déjà versée, ambiguë — elle
 * attend qu'une personne désigne l'usager parmi les candidats —, ou rejetée.
 *
 * @param usager    l'usager à qui la verser, quand il est sûr
 * @param candidats les usagers entre lesquels une personne choisit, quand la ligne est ambiguë
 */
public record IssueRsipa(Nature nature, Optional<UsagerApparie> usager, List<UsagerApparie> candidats,
                         Optional<MotifRsipa> motif) {

    /** Les issues possibles d'une ligne. */
    public enum Nature { A_VERSER, DEJA_VERSEE, AMBIGUE, REJETEE }

    public IssueRsipa {
        usager = usager == null ? Optional.empty() : usager;
        candidats = candidats == null ? List.of() : List.copyOf(candidats);
        motif = motif == null ? Optional.empty() : motif;
        if (nature == null || nature == Nature.A_VERSER && usager.isEmpty()
                || nature == Nature.AMBIGUE && (candidats.isEmpty() || motif.isEmpty())
                || nature == Nature.REJETEE && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.usager.issue-rsipa-complete",
                    "Une ligne à verser nomme son usager; une ligne ambiguë, ses candidats et son motif; une ligne rejetée, son motif.");
        }
    }

    static IssueRsipa aVerser(UsagerApparie usager) {
        return new IssueRsipa(Nature.A_VERSER, Optional.of(usager), List.of(), Optional.empty());
    }

    static IssueRsipa dejaVersee() {
        return new IssueRsipa(Nature.DEJA_VERSEE, Optional.empty(), List.of(), Optional.empty());
    }

    static IssueRsipa ambigue(List<UsagerApparie> candidats, MotifRsipa motif) {
        return new IssueRsipa(Nature.AMBIGUE, Optional.empty(), candidats, Optional.of(motif));
    }

    static IssueRsipa rejetee(MotifRsipa motif) {
        return new IssueRsipa(Nature.REJETEE, Optional.empty(), List.of(), Optional.of(motif));
    }
}
