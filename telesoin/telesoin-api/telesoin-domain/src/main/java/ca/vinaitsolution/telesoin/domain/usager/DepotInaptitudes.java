package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;
import java.util.Optional;

/** Port : les inaptitudes consignées aux fiches, dans l'établissement du contexte (US-646). Rien ne s'y efface. */
public interface DepotInaptitudes {

    void enregistrer(InaptitudeDeLUsager inaptitude);

    /** Les inaptitudes consignées à cette fiche, levées ou non, les plus récentes d'abord. */
    List<InaptitudeDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager);

    /** L'inaptitude en vigueur à cette fiche : consignée et non levée. */
    default Optional<InaptitudeDeLUsager> enVigueur(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return deLaFiche(contexte, usager).stream().filter(InaptitudeDeLUsager::estEnVigueur).findFirst();
    }
}
