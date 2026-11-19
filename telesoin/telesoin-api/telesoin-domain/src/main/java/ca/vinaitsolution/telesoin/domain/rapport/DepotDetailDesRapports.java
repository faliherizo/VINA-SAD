package ca.vinaitsolution.telesoin.domain.rapport;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.PorteeDeLecture;
import java.util.List;
import java.util.Map;

/**
 * Port de l'accès au détail d'un indicateur (critère 11.2 du Devis, ADR-0034). Lecture seule.
 *
 * <p>Le détail relit les mêmes faits que l'agrégat, sous les mêmes filtres de période et de territoire,
 * puis ne garde que les éléments de la ligne forée. La portée d'équipe est donnée au dépôt, qui la
 * traduit en clause : la liste ne lit jamais ce que la personne ne verrait pas dans la liste d'origine.
 */
public interface DepotDetailDesRapports {

    /**
     * @param ligne valeurs des dimensions de la ligne forée ({@link DetailOffert#ligne})
     * @return au plus {@link DetailOffert#LIGNES_AU_PLUS} + 1 éléments, pour que l'appelant sache qu'il y en a trop
     */
    List<LigneDeDetail> detail(ContexteAutorisation contexte, DetailOffert offert, PortefeuilleRapport portefeuille,
                               Map<String, String> ligne, PorteeDeLecture portee);
}
