package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des accusés de réception de fin de contrat, consommé par {@link DepotFinsDeContratJpa} seul. */
public interface AccusesDeFinDeContratRepository extends JpaRepository<AccuseDeFinDeContratJpa, String> {
}
