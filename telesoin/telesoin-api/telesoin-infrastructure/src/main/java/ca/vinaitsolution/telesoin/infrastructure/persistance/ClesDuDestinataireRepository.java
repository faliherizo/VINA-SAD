package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data du registre des clés du destinataire, consommé par {@link DepotClesDuDestinataireJpa} seul. */
public interface ClesDuDestinataireRepository extends JpaRepository<CleDuDestinataireJpa, UUID> {

    /** La plus récente, en vigueur. */
    Optional<CleDuDestinataireJpa> findFirstByEtablissementOrderByEnregistreeADescIdAsc(String etablissement);
}
