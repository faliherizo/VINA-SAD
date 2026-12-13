package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des versions des messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface VersionsDeMessagesRepository
        extends JpaRepository<VersionDeMessageDEchangeJpa, VersionDeMessageDEchangeJpa.Cle> {

    List<VersionDeMessageDEchangeJpa> findByEtablissementAndMessageInOrderByNumeroAsc(String etablissement,
                                                                                      Collection<UUID> messages);
}
