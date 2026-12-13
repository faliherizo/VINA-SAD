package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Dépôt Spring Data des traitements des messages d'interface (ADR-0063; ADR-0229), en ajout seul, consommé par
 * {@link DepotMessagesDInterfaceJpa} seul.
 */
public interface TraitementsDeMessageRepository extends Repository<TraitementDeMessageJpa, TraitementDeMessageJpa.Cle> {

    TraitementDeMessageJpa save(TraitementDeMessageJpa traitement);

    /** Les traitements de ces messages de l'établissement, dans l'ordre de leur rang. */
    List<TraitementDeMessageJpa> findByEtablissementAndMessageIdInOrderByRang(String etablissement,
                                                                               Collection<UUID> messages);
}
