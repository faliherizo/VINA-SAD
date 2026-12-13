package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du registre des clés, consommé par {@link RegistreDesClesJpa} seul. */
public interface EvenementsDeClesRepository extends JpaRepository<EvenementDeCleJpa, UUID> {

    List<EvenementDeCleJpa> findByEtablissementOrderByLeAscIdentifiantAsc(String etablissement);
}
