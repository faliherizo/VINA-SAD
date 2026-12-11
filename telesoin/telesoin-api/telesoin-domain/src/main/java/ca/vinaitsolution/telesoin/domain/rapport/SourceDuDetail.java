package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.List;
import java.util.Map;

/**
 * Port de lecture du détail d'un rapport (critère 11.2 du Devis, ADR-0034 et ADR-0220) : une source par rapport
 * détaillé, inscrite au {@link CatalogueDesDetails}. Lecture seule.
 *
 * <p>Une source relit les mêmes faits que l'agrégat, sous les mêmes filtres de période et de territoire, puis ne garde
 * que les éléments de la ligne forée. La portée d'équipe lui est donnée, qu'elle traduit en clause : la liste ne lit
 * jamais ce que la personne ne verrait pas dans la liste d'origine.
 */
public interface SourceDuDetail {

    /** Le détail que cette source sert : son rapport, ses dimensions, ses colonnes et le droit de ses données. */
    DetailOffert offert();

    /**
     * @param ligne valeurs des dimensions de la ligne forée ({@link DetailOffert#ligne})
     * @return au plus {@link DetailOffert#LIGNES_AU_PLUS} + 1 éléments, pour que l'appelant sache qu'il y en a trop
     */
    List<LigneDeDetail> detail(ContexteAutorisation contexte, PortefeuilleRapport portefeuille,
                               Map<String, String> ligne, PorteeDeLecture portee);
}
