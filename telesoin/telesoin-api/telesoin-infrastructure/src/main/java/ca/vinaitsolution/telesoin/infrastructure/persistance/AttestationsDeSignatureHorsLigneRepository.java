package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Dépôt Spring Data des attestations de notes signées hors ligne, en ajout seul, consommé par
 * {@link DepotAttestationsDeSignatureHorsLigneJpa}.
 */
public interface AttestationsDeSignatureHorsLigneRepository
        extends JpaRepository<AttestationDeSignatureHorsLigneJpa, UUID> {

    Optional<AttestationDeSignatureHorsLigneJpa> findByEtablissementAndNote(String etablissement, UUID note);
}
