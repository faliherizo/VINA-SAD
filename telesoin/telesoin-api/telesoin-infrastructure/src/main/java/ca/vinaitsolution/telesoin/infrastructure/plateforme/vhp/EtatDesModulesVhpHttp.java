package ca.vinaitsolution.telesoin.infrastructure.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDuModuleVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Lit l'état du module SAD d'un tenant auprès de {@code plateforme-api} :
 * {@code GET /api/v1/service/locataires/{uuid}/modules/{module}} (US-639, écart G-1).
 */
public final class EtatDesModulesVhpHttp implements EtatDesModulesVhp {

    public static final String PORTEE = "vhp.plateforme.activations";

    private static final Logger JOURNAL = LoggerFactory.getLogger(EtatDesModulesVhpHttp.class);

    private final AppelsDeLaPlateformeVhp appels;

    /** @param appels sous la portée {@link #PORTEE} */
    public EtatDesModulesVhpHttp(AppelsDeLaPlateformeVhp appels) {
        this.appels = appels;
    }

    @Override
    public EtatDuModuleVhp etat(LocataireVhp locataire) {
        try {
            return interpreter(appels.lire(
                    "/api/v1/service/locataires/" + locataire + "/modules/" + appels.module()), locataire);
        } catch (PlateformeVhpIndisponible panne) {
            JOURNAL.warn("État du module {} du tenant VHP {} invérifiable : {}", appels.module(), locataire,
                    panne.getMessage());
            return EtatDuModuleVhp.INVERIFIABLE;
        }
    }

    /* Seul un « moduleActif » booléen, pour ce module-ci, compte pour une réponse : le reste ne prouve rien. */
    private EtatDuModuleVhp interpreter(JsonNode corps, LocataireVhp locataire) {
        JsonNode actif = corps.path("moduleActif");
        if (!appels.module().equals(corps.path("module").asText()) || !actif.isBoolean()) {
            JOURNAL.warn("État du module {} du tenant VHP {} invérifiable : réponse hors contrat.", appels.module(),
                    locataire);
            return EtatDuModuleVhp.INVERIFIABLE;
        }
        return actif.booleanValue() ? EtatDuModuleVhp.ACTIF : EtatDuModuleVhp.INACTIF;
    }
}
