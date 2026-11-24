package ca.vinaitsolution.telesoin.domain.analytique;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port de lecture des vues analytiques pour une personne connectée à l'application (critère 11.3, ADR-0098).
 *
 * <p>La base cloisonne elle-même : les vues ne rendent que les lignes de l'établissement de la session. Le
 * catalogue est le dictionnaire de données des vues : noms, natures et commentaires tirés de la base.
 */
public interface LecteurAnalytique {

    CatalogueAnalytique catalogue();

    ResultatAnalytique lire(IdentifiantEtablissement etablissement, RequeteAnalytique requete, PageDeLecture page);
}
