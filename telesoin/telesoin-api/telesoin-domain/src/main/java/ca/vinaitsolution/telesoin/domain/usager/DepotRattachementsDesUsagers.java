package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Port des rattachements des usagers, toujours lus dans l'établissement du contexte. */
public interface DepotRattachementsDesUsagers {

    void enregistrer(RattachementDeLUsager rattachement);

    /** Rattachements de ces usagers, en une interrogation; un usager non rattaché est absent. */
    List<RattachementDeLUsager> deCes(ContexteAutorisation contexte, Collection<IdentifiantUsager> usagers);

    /**
     * Usagers par territoire, puis par programme, comptés en base : la charge se lit sur des milliers
     * d'usagers (3 715 au long cours en Gaspésie, 7 150 au Bas-Saint-Laurent), non en les chargeant.
     */
    Map<String, Long> usagersParTerritoire(ContexteAutorisation contexte);

    Map<String, Map<IdentifiantValeur, Long>> usagersParTerritoireEtProgramme(ContexteAutorisation contexte);
}
