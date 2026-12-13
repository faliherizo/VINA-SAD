package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de l'historique des surcharges de libellés, consommé par {@link DepotSurchargesDeLibellesJpa}. */
public interface SurchargesDeLibellesRepository extends JpaRepository<SurchargeDeLibelleJpa, UUID> {

    List<SurchargeDeLibelleJpa> findByEtablissementOrderBySaisieAAscRangAsc(String etablissement);
}
