package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data du registre des champs d'exercice, consommé par {@link DepotChampsDExerciceJpa} seul. */
public interface MouvementsDeChampsDExerciceRepository extends JpaRepository<MouvementDeChampDExerciceJpa, UUID> {

    List<MouvementDeChampDExerciceJpa> findByEtablissementAndCompteOrderByRangAsc(String etablissement, String compte);

    /** Le rang le plus haut des mouvements du compte, zéro s'il n'en a aucun. */
    @Query("""
            select coalesce(max(m.rang), 0L) from MouvementDeChampDExerciceJpa m
             where m.etablissement = :etablissement and m.compte = :compte
            """)
    long dernierRang(@Param("etablissement") String etablissement, @Param("compte") String compte);
}
