package ca.vinaitsolution.telesoin.infrastructure.persistance;

import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des tarifs inscrits par les grilles tarifaires, consommé par {@link DepotGrillesTarifairesJpa}. */
public interface TarifsDeGrillesRepository extends JpaRepository<TarifDeGrilleJpa, TarifDeGrilleJpa.Cle> {
}
