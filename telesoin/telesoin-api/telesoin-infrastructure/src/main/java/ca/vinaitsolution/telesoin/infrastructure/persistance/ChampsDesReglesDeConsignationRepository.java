package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des champs autorisés par les règles de consignation, consommé par {@link DepotReglesDeConsignationJpa}. */
public interface ChampsDesReglesDeConsignationRepository
        extends JpaRepository<ChampDeRegleDeConsignationJpa, ChampDeRegleDeConsignationJpa.Cle> {

    List<ChampDeRegleDeConsignationJpa> findByRegleIdIn(Collection<UUID> regles);
}
