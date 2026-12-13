package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des pièces déposées par les partenaires, consommé par {@link DepotPiecesDeposeesJpa} seul. */
public interface PiecesDeposeesRepository extends JpaRepository<PieceDeposeeJpa, UUID> {

    /** Une pièce déposée et la décision prise sur elle, s'il y en a une. */
    record PieceLue(PieceDeposeeJpa piece, DecisionSurPieceDeposeeJpa decision) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PiecesDeposeesRepository$PieceLue(p, d)
              from PieceDeposeeJpa p left join DecisionSurPieceDeposeeJpa d on d.depot = p.identifiant
             where p.etablissement = :etablissement and p.identifiant = :depot
            """)
    List<PieceLue> depot(@Param("etablissement") String etablissement, @Param("depot") UUID depot);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.PiecesDeposeesRepository$PieceLue(p, d)
              from PieceDeposeeJpa p left join DecisionSurPieceDeposeeJpa d on d.depot = p.identifiant
             where p.etablissement = :etablissement and p.mandat in :mandats
             order by p.deposeLe desc, p.identifiant
            """)
    List<PieceLue> desMandats(@Param("etablissement") String etablissement,
                              @Param("mandats") Collection<UUID> mandats);
}
