package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des lectures des plans partagés, consommé par {@link DepotPlansPartagesJpa} seul. */
public interface ConsultationsDesPlansPartagesRepository extends JpaRepository<ConsultationDuPlanPartageJpa, UUID> {

    List<ConsultationDuPlanPartageJpa> findByEtablissementAndUsagerOrderByConsulteLeDescIdentifiantAsc(
            String etablissement, UUID usager);

    List<ConsultationDuPlanPartageJpa> findByEtablissementAndPlanOrderByConsulteLeDescIdentifiantAsc(
            String etablissement, UUID plan);
}
