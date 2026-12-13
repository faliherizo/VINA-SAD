package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotEvaluationsRsipa;
import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Évaluations du RSIPA versées au dossier (addenda 1, Q13; Liquibase 220; ADR-0177; ADR-0229). Une évaluation s'insère
 * et ne se réécrit jamais; l'index unique de son empreinte dans l'établissement rend un second versement sans effet,
 * même concurrent.
 */
@Repository
public class DepotEvaluationsRsipaJpa implements DepotEvaluationsRsipa {

    /** Les empreintes cherchées par paquets : un fichier en porte jusqu'à cinq mille. */
    private static final int PAQUET = 1_000;

    private final EvaluationsRsipaRepository evaluations;

    public DepotEvaluationsRsipaJpa(EvaluationsRsipaRepository evaluations) {
        this.evaluations = evaluations;
    }

    @Override
    @Transactional
    public Set<String> verser(List<EvaluationRsipa> versees) {
        Set<String> empreintes = new LinkedHashSet<>();
        for (EvaluationRsipa evaluation : versees) {
            if (evaluations.verser(evaluation) == 1) {
                empreintes.add(evaluation.provenance().empreinte());
            }
        }
        return empreintes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EvaluationRsipa> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return evaluations.findByEtablissementAndUsagerOrderByEvalueeLeDescImporteeLeDescIdentifiantAsc(
                contexte.etablissement().code(), usager.valeur()).stream().map(EvaluationRsipaJpa::versDomaine).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> dejaVersees(ContexteAutorisation contexte, Collection<String> empreintes) {
        List<String> cherchees = new ArrayList<>(new HashSet<>(empreintes));
        Set<String> trouvees = new HashSet<>();
        for (int debut = 0; debut < cherchees.size(); debut += PAQUET) {
            trouvees.addAll(evaluations.empreintesVersees(contexte.etablissement().code(),
                    cherchees.subList(debut, Math.min(debut + PAQUET, cherchees.size()))));
        }
        return trouvees;
    }
}
