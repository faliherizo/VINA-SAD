package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des messages échangés sous les mandats, consommé par {@link DepotMandatsJpa} seul. */
public interface MessagesDeMandatsRepository extends JpaRepository<MessageDeMandatJpa, UUID> {

    List<MessageDeMandatJpa> findByEtablissementAndMandatInOrderByEcritLeAscIdentifiantAsc(String etablissement,
                                                                                          Collection<UUID> mandats);
}
