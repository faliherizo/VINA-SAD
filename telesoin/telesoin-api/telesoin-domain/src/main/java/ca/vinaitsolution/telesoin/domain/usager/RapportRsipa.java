package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Le compte rendu, ligne par ligne, d'un fichier du RSIPA (addenda 1, Q13; ADR-0177) : ce qui sera versé et à qui, ce
 * qui l'est déjà, ce qui attend une décision et ce qui est rejeté. L'essai à blanc le montre; le versement le refait
 * sur le même fichier et ne verse que ce qu'il annonce, plus les lignes ambiguës qu'une personne a tranchées.
 */
public record RapportRsipa(List<Ligne> lignes) {

    /** Une ligne du fichier et ce qu'il en advient. */
    public record Ligne(LigneRsipa lue, IssueRsipa issue) {
    }

    /** Une évaluation à verser au dossier d'un usager. */
    public record AVerser(int numero, IdentifiantUsager usager, EvaluationRsipaLue evaluation) {
    }

    public RapportRsipa {
        lignes = List.copyOf(lignes);
    }

    /**
     * @param dejaVersees les empreintes des évaluations que l'établissement a déjà reçues
     */
    public static RapportRsipa etablir(List<LigneRsipa> lues, CandidatsRsipa candidats, Set<String> dejaVersees) {
        Set<String> vues = new HashSet<>();
        return new RapportRsipa(lues.stream().map(ligne -> new Ligne(ligne, issue(ligne, candidats, dejaVersees,
                vues))).toList());
    }

    private static IssueRsipa issue(LigneRsipa ligne, CandidatsRsipa candidats, Set<String> dejaVersees,
                                    Set<String> vues) {
        if (ligne.evaluation().isEmpty()) {
            return IssueRsipa.rejetee(ligne.rejet().orElseThrow());
        }
        EvaluationRsipaLue evaluation = ligne.evaluation().get();
        String empreinte = evaluation.empreinte();
        if (!vues.add(empreinte)) {
            return IssueRsipa.rejetee(MotifRsipa.LIGNE_EN_DOUBLE);
        }
        return dejaVersees.contains(empreinte) ? IssueRsipa.dejaVersee()
                : AppariementRsipa.apparier(evaluation, candidats);
    }

    /** Les NAM que les lignes lues portent : ceux dont il faut chercher l'usager. */
    public static Set<NumeroAssuranceMaladie> nams(List<LigneRsipa> lues) {
        return identifications(lues, identification -> identification.nam());
    }

    /** Les identifiants sources que les lignes lues portent. */
    public static Set<String> identifiantsSources(List<LigneRsipa> lues) {
        return identifications(lues, identification -> identification.identifiantSource());
    }

    /** Les empreintes des évaluations lues : celles dont il faut savoir si elles sont déjà versées. */
    public static Set<String> empreintes(List<LigneRsipa> lues) {
        return lues.stream().flatMap(ligne -> ligne.evaluation().stream()).map(EvaluationRsipaLue::empreinte)
                .collect(Collectors.toSet());
    }

    private static <T> Set<T> identifications(List<LigneRsipa> lues,
                                              Function<EvaluationRsipaLue.Identification, Optional<T>> lecture) {
        return lues.stream().flatMap(ligne -> ligne.evaluation().stream())
                .flatMap(evaluation -> lecture.apply(evaluation.identification()).stream()).collect(Collectors.toSet());
    }

    /** Le nombre de lignes de cette issue. */
    public long compte(IssueRsipa.Nature nature) {
        return lignes.stream().filter(ligne -> ligne.issue().nature() == nature).count();
    }

    /**
     * Ce qu'un versement verse : les lignes à verser, et les lignes ambiguës qu'une personne a tranchées.
     *
     * @param decisions pour une ligne ambiguë, par son numéro, l'usager choisi parmi ses candidats
     */
    public List<AVerser> aVerser(Map<Integer, IdentifiantUsager> decisions) {
        Map<Integer, Ligne> parNumero = lignes.stream().collect(Collectors.toMap(ligne -> ligne.lue().numero(),
                Function.identity()));
        decisions.forEach((numero, usager) -> exigerDecidable(parNumero.get(numero), numero, usager));
        return lignes.stream().flatMap(ligne -> versee(ligne, decisions).stream()).toList();
    }

    private static Optional<AVerser> versee(Ligne ligne, Map<Integer, IdentifiantUsager> decisions) {
        int numero = ligne.lue().numero();
        Optional<IdentifiantUsager> usager = ligne.issue().nature() == IssueRsipa.Nature.A_VERSER
                ? ligne.issue().usager().map(UsagerApparie::usager) : Optional.ofNullable(decisions.get(numero));
        return usager.map(choisi -> new AVerser(numero, choisi, ligne.lue().evaluation().orElseThrow()));
    }

    private static void exigerDecidable(Ligne ligne, int numero, IdentifiantUsager usager) {
        if (ligne == null || ligne.issue().nature() != IssueRsipa.Nature.AMBIGUE) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-decision-hors-ambiguite",
                    "La ligne {{ligne}} n'attend aucune décision : seule une ligne ambiguë se tranche.",
                    ParametreDeRefus.nombre("ligne", numero));
        }
        if (ligne.issue().candidats().stream().noneMatch(candidat -> candidat.usager().equals(usager))) {
            throw new RegleMetierViolee("refus.domaine.usager.rsipa-decision-hors-candidats",
                    "Pour la ligne {{ligne}}, choisissez l'usager parmi ceux que ses identifiants désignent.",
                    ParametreDeRefus.nombre("ligne", numero));
        }
    }
}
