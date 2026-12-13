package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des incompatibilités de permissions, consommé par {@link DepotIncompatibilitesDePermissionsJpa} seul. */
public interface IncompatibilitesDePermissionsRepository extends JpaRepository<IncompatibiliteDePermissionsJpa, UUID> {

    List<IncompatibiliteDePermissionsJpa> findByEtablissementAndLeveeLeIsNullOrderByPremiereAscSecondeAsc(
            String etablissement);

    /** Lève la règle en vigueur de cet établissement; une règle déjà levée garde sa première levée. */
    @Modifying
    @Query("""
            update IncompatibiliteDePermissionsJpa i set i.leveePar = :par, i.leveeLe = :le
             where i.identifiant = :identifiant and i.etablissement = :etablissement and i.leveeLe is null
            """)
    int lever(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant,
              @Param("par") String par, @Param("le") Instant le);
}
