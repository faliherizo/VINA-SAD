package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des partages de pièces avec les partenaires, consommé par {@link DepotPartagesDePiecesJpa} seul. */
public interface PartagesDePiecesRepository extends JpaRepository<PartageDePieceJpa, UUID> {

    /** Un partage et son retrait, s'il en a un. */
    record PartageLu(PartageDePieceJpa partage, RetraitDePartageDePieceJpa retrait) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PartagesDePiecesRepository$PartageLu(p, r)
              from PartageDePieceJpa p left join RetraitDePartageDePieceJpa r on r.partage = p.identifiant
             where p.etablissement = :etablissement and p.identifiant = :partage
            """)
    List<PartageLu> partage(@Param("etablissement") String etablissement, @Param("partage") UUID partage);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PartagesDePiecesRepository$PartageLu(p, r)
              from PartageDePieceJpa p left join RetraitDePartageDePieceJpa r on r.partage = p.identifiant
             where p.etablissement = :etablissement and p.mandat in :mandats
             order by p.partageLe desc, p.identifiant
            """)
    List<PartageLu> desMandats(@Param("etablissement") String etablissement,
                               @Param("mandats") Collection<UUID> mandats);
}
