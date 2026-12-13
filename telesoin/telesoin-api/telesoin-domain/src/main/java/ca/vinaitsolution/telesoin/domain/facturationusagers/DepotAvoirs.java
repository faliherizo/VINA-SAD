package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/** Port des avoirs, en ajout seul (US-630, ADR-0250). */
public interface DepotAvoirs {

    /** Les avoirs de ce mois, par rang. */
    List<Avoir> du(IdentifiantEtablissement etablissement, MoisDeFacturation mois);

    /**
     * Ajoute un avoir.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si ce rang existe déjà pour le mois : deux
     *         émissions simultanées n'en gardent qu'une
     */
    void ajouter(Avoir avoir);
}
