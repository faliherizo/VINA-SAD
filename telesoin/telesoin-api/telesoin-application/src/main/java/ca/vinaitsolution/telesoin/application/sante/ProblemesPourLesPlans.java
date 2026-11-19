package ca.vinaitsolution.telesoin.application.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.plan.ProblemesDuDossier;
import ca.vinaitsolution.telesoin.domain.sante.DepotProblemes;
import ca.vinaitsolution.telesoin.domain.sante.ProblemeDeSante;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * La liste des problèmes du dossier, telle que les plans d'intervention la lisent (ADR-0030) : un
 * identifiant et un libellé par problème, rien d'autre ne quitte le contexte « santé » (AD-36).
 */
public class ProblemesPourLesPlans implements ProblemesDuDossier {

    private final DepotProblemes depotProblemes;

    public ProblemesPourLesPlans(DepotProblemes depotProblemes) {
        this.depotProblemes = depotProblemes;
    }

    @Override
    public Map<UUID, String> libelles(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return depotProblemes.duDossier(contexte, usager).stream()
                .collect(Collectors.toMap(ProblemeDeSante::identifiant, ProblemeDeSante::libelle, (un, autre) -> un));
    }
}
