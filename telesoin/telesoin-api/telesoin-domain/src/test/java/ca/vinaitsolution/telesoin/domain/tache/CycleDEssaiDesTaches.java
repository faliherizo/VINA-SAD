package ca.vinaitsolution.telesoin.domain.tache;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import java.time.Instant;

/** Le cycle par défaut des tâches, publié en version 1, pour les essais du domaine. */
public final class CycleDEssaiDesTaches {

    public static final DefinitionDeCycleDeVie CYCLE = DefinitionDeCycleDeVie.publier(
            CycleDeVieDesTaches.DECLARATION, CycleDeVieDesTaches.DECLARATION.parDefaut(),
            new DefinitionDeCycleDeVie.Publication(1, "plateforme", Instant.EPOCH, permission -> true));

    private CycleDEssaiDesTaches() {
    }
}
