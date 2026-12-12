package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * La vue regroupée demandée alors que l'établissement a retenu la redirection (US-637, ADR-0243) : le contenu des
 * dossiers versés ne se montre pas réuni à celui du dossier conservé.
 */
public class VueRegroupeeNonRetenue extends RegleMetierViolee {

    public VueRegroupeeNonRetenue() {
        super("refus.domaine.usager.vue-regroupee-non-retenue",
                "Votre établissement n'a pas retenu la vue regroupée des dossiers fusionnés : un dossier versé mène au "
                        + "dossier conservé.");
    }
}
