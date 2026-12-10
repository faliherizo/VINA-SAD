package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Devis 16.12 (ADR-0086) — une instance refuse de démarrer sur une base dont l'empreinte ne lui permet pas d'y
 * travailler : une base de production hors de la production, l'inverse, ou une base dont l'empreinte a disparu.
 * Chaque cas a son exception.
 */
public abstract class EnvironnementIncompatible extends RegleMetierViolee {

    static final String PROCEDURE = "docs/XX977349-261102/analyse/05_gouvernance/"
            + "19_environnements_de_test_et_de_formation.md";

    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    protected EnvironnementIncompatible(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
