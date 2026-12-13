package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data du registre des demandes de transmission, consommé par {@link DepotDemandesDeTransmissionJpa}. */
public interface DemandesDeTransmissionRepository extends JpaRepository<DemandeDeTransmissionJpa, UUID> {

    Optional<DemandeDeTransmissionJpa> findByEtablissementAndId(String etablissement, UUID id);

    List<DemandeDeTransmissionJpa> findByEtablissementOrderByRecueLeDescConsigneeADesc(String etablissement);

    /**
     * Inscrit la remise d'une demande consignée qui n'en a pas encore; ne touche ni une demande d'un autre
     * établissement, ni une demande déjà remise.
     *
     * @return 1 si la demande existe dans l'établissement sans remise, 0 sinon
     */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            update DemandeDeTransmissionJpa d set d.paquetRemis = :paquet, d.remiseA = :remiseA,
                   d.empreinteRemise = :empreinte
             where d.id = :id and d.etablissement = :etablissement and d.paquetRemis is null
            """)
    int remettre(@Param("id") UUID id, @Param("etablissement") String etablissement, @Param("paquet") UUID paquet,
                 @Param("remiseA") Instant remiseA, @Param("empreinte") String empreinte);
}
