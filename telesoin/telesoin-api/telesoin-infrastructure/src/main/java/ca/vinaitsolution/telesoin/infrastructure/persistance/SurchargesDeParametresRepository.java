package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data de l'historique des surcharges locales, consommé par {@link DepotSurchargesDeParametresJpa}. */
public interface SurchargesDeParametresRepository
        extends JpaRepository<SurchargeDeParametreJpa, SurchargeDeParametreJpa.Cle> {

    List<SurchargeDeParametreJpa> findByEtablissementAndModuleOrderBySaisieAAsc(String etablissement, String module);
}
