package ca.vinaitsolution.telesoin.domain.cles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port des versions enveloppées du sel de pseudonymisation (ADR-0101), en ajout seul : une version ne se réécrit
 * ni ne s'efface, sauf par la destruction de fin de contrat.
 */
public interface DepotSelsEnveloppes {

    /**
     * Ajoute une version si l'établissement ne l'a pas déjà; deux créations concurrentes de la même version n'en
     * gardent qu'une.
     *
     * @return vrai si la version a été ajoutée, faux si elle existait déjà
     */
    boolean ajouterSiAbsente(SelEnveloppe sel);

    /** Les versions de l'établissement, de la plus ancienne à la plus récente. */
    List<SelEnveloppe> versions(IdentifiantEtablissement etablissement);
}
