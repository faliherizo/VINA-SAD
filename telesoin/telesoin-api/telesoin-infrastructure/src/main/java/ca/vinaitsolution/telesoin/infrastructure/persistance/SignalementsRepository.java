package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partenaire.Signalement;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des signalements faits sous les mandats, consommé par {@link DepotMandatsJpa} seul. */
public interface SignalementsRepository extends JpaRepository<SignalementJpa, UUID> {

    Optional<SignalementJpa> findByEtablissementAndIdentifiant(String etablissement, UUID identifiant);

    List<SignalementJpa> findByEtablissementAndMandatInOrderBySignaleLeDescIdentifiantAsc(String etablissement,
                                                                                         Collection<UUID> mandats);

    /**
     * Inscrit la prise en charge du signalement s'il n'est pas déjà pris en charge, en une seule instruction : de deux
     * prises en charge simultanées, une seule écrit. L'établissement est celui de la portée de la transaction.
     *
     * @return 1 si la prise en charge est inscrite, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            update SignalementJpa s set s.prisEnChargePar = :#{#prise.par()}, s.prisEnChargeLe = :#{#prise.le()},
                   s.suite = :#{#prise.suite()}
             where s.identifiant = :signalement and s.prisEnChargePar is null
            """)
    int prendreEnCharge(@Param("signalement") UUID signalement, @Param("prise") Signalement.PriseEnCharge prise);
}
