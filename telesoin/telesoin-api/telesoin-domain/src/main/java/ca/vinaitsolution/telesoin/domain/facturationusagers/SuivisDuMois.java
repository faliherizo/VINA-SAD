package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de lecture des épisodes de suivi pour la facturation (US-630, ADR-0250) : les épisodes de l'établissement
 * ouverts au moins un jour du mois, réduits à ce que le décompte lit. La facturation ne touche jamais les tables du
 * suivi; l'adaptateur les lit pour elle.
 */
public interface SuivisDuMois {

    List<SuiviDuMois> lire(IdentifiantEtablissement etablissement, MoisDeFacturation mois);
}
