package ca.vinaitsolution.telesoin.domain.securite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Port des détections proposées et de leur qualification, en ajout seul. */
public interface DepotDetections {

    /** Détections encore à qualifier, tous établissements — la plus ancienne d'abord. */
    List<Detection> aQualifier();

    /** Détections d'un établissement relevées depuis cet instant, qualifiées ou non. */
    List<Detection> releveesDepuis(IdentifiantEtablissement etablissement, Instant depuis);

    Optional<Detection> de(IdentifiantEtablissement etablissement, UUID detection);

    void proposer(Detection detection);

    void qualifier(UUID detection, Qualification qualification);
}
