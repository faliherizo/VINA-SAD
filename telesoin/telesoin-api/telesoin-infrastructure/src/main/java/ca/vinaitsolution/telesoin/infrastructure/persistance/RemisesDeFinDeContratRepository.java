package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des remises de fin de contrat, consommé par {@link DepotFinsDeContratJpa} seul. */
public interface RemisesDeFinDeContratRepository extends JpaRepository<RemiseDeFinDeContratJpa, String> {
}
