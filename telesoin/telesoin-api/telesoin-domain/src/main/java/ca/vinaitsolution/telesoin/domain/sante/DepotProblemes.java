package ca.vinaitsolution.telesoin.domain.sante;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port de conservation des problèmes de santé. */
public interface DepotProblemes {

    void enregistrer(ProblemeDeSante probleme);

    Optional<ProblemeDeSante> parIdentifiant(ContexteAutorisation contexte, UUID identifiant);

    /**
     * Tous les problèmes du dossier, actifs et résolus, du plus récemment constaté au plus ancien.
     *
     * <p>Rendus ensemble plutôt que par deux lectures : l'arbitrage du doublon (règle P6) a besoin
     * des actifs, et l'écran a besoin des deux. Deux méthodes feraient deux allers-retours pour un
     * dossier qui en compte rarement plus de dix lignes.
     */
    List<ProblemeDeSante> duDossier(ContexteAutorisation contexte, IdentifiantUsager usager);
}
