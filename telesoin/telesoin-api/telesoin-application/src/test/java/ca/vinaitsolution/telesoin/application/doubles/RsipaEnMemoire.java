package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.DepotFormatsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import ca.vinaitsolution.telesoin.domain.usager.FormatDImportRsipa;
import ca.vinaitsolution.telesoin.domain.usager.RepertoireRsipaDesUsagers;
import ca.vinaitsolution.telesoin.domain.usager.UsagerApparie;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Doubles en mémoire de l'import du RSIPA (ADR-0177), tenus par les mêmes contrats que les adaptateurs JDBC. */
public final class RsipaEnMemoire {

    private RsipaEnMemoire() {
    }

    /** Les évaluations versées, en ajout seul; une empreinte ne se verse qu'une fois par établissement. */
    public static class Evaluations implements DepotEvaluationsRsipa {

        private final List<EvaluationRsipa> contenu = new ArrayList<>();

        @Override
        public Set<String> verser(List<EvaluationRsipa> evaluations) {
            Set<String> versees = new LinkedHashSet<>();
            for (EvaluationRsipa evaluation : evaluations) {
                String empreinte = evaluation.provenance().empreinte();
                if (contenu.stream().noneMatch(autre -> autre.etablissement().equals(evaluation.etablissement())
                        && autre.provenance().empreinte().equals(empreinte))) {
                    contenu.add(evaluation);
                    versees.add(empreinte);
                }
            }
            return versees;
        }

        @Override
        public List<EvaluationRsipa> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
            return contenu.stream().filter(evaluation -> evaluation.etablissement().equals(contexte.etablissement()))
                    .filter(evaluation -> evaluation.usager().equals(usager))
                    .sorted(Comparator.comparing((EvaluationRsipa evaluation) -> evaluation.contenu().evalueeLe())
                            .thenComparing(evaluation -> evaluation.provenance().importeLe()).reversed())
                    .toList();
        }

        @Override
        public Set<String> dejaVersees(ContexteAutorisation contexte, Collection<String> empreintes) {
            return contenu.stream().filter(evaluation -> evaluation.etablissement().equals(contexte.etablissement()))
                    .map(evaluation -> evaluation.provenance().empreinte()).filter(empreintes::contains)
                    .collect(Collectors.toSet());
        }
    }

    /** Les versions du format, par établissement; un numéro ne se déclare qu'une fois. */
    public static class Formats implements DepotFormatsRsipa {

        private final Map<IdentifiantEtablissement, List<FormatDImportRsipa>> parEtablissement = new HashMap<>();

        @Override
        public List<FormatDImportRsipa> versions(ContexteAutorisation contexte) {
            return List.copyOf(parEtablissement.getOrDefault(contexte.etablissement(), List.of()));
        }

        @Override
        public void declarer(ContexteAutorisation contexte, FormatDImportRsipa format) {
            List<FormatDImportRsipa> versions = parEtablissement.computeIfAbsent(contexte.etablissement(),
                    etablissement -> new ArrayList<>());
            if (versions.stream().anyMatch(version -> version.version() == format.version())) {
                throw new RegleMetierViolee("refus.domaine.usager.rsipa-format-version-deja-declaree",
                        "Cette version du format est déjà décrite : relisez le format en vigueur.");
            }
            versions.add(format);
        }
    }

    /** Les usagers que désignent un NAM ou un identifiant source, par établissement. */
    public static class Repertoire implements RepertoireRsipaDesUsagers {

        private record Inscrit(IdentifiantEtablissement etablissement, UsagerApparie usager,
                               NumeroAssuranceMaladie nam, Map<String, String> identifiants) {
        }

        private final List<Inscrit> inscrits = new ArrayList<>();

        /**
         * @param identifiants l'identifiant de l'usager, par code de système source
         */
        public UsagerApparie inscrire(IdentifiantEtablissement etablissement, UsagerApparie usager,
                                      NumeroAssuranceMaladie nam, Map<String, String> identifiants) {
            inscrits.add(new Inscrit(etablissement, usager, nam, Map.copyOf(identifiants)));
            return usager;
        }

        @Override
        public Map<NumeroAssuranceMaladie, UsagerApparie> parNams(ContexteAutorisation contexte,
                                                                 Collection<NumeroAssuranceMaladie> nams) {
            return inscrits.stream().filter(inscrit -> inscrit.etablissement().equals(contexte.etablissement()))
                    .filter(inscrit -> nams.contains(inscrit.nam()))
                    .collect(Collectors.toMap(Inscrit::nam, Inscrit::usager));
        }

        @Override
        public Map<String, List<UsagerApparie>> parIdentifiantsSources(ContexteAutorisation contexte,
                                                                      String systemeSource,
                                                                      Collection<String> identifiants) {
            return inscrits.stream().filter(inscrit -> inscrit.etablissement().equals(contexte.etablissement()))
                    .filter(inscrit -> inscrit.identifiants().containsKey(systemeSource))
                    .filter(inscrit -> identifiants.contains(inscrit.identifiants().get(systemeSource)))
                    .collect(Collectors.groupingBy(inscrit -> inscrit.identifiants().get(systemeSource),
                            Collectors.mapping(Inscrit::usager, Collectors.toList())));
        }
    }
}
