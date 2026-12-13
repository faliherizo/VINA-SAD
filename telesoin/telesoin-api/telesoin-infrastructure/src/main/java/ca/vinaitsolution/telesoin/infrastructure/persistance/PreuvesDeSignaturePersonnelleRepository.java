package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des preuves de signatures personnelles, en ajout seul, consommé par {@link DepotSignaturesPersonnellesJpa}. */
public interface PreuvesDeSignaturePersonnelleRepository extends JpaRepository<PreuveDeSignaturePersonnelleJpa, UUID> {

    /** Les preuves des actes de ce dossier. */
    @Query("""
            select p from PreuveDeSignaturePersonnelleJpa p
            where p.etablissement = :etablissement
              and p.acteDeSignature in (select a.identifiant from ActeDeSignatureJpa a where a.documentSigne = :dossier)
            """)
    List<PreuveDeSignaturePersonnelleJpa> duDossier(@Param("etablissement") String etablissement,
                                                     @Param("dossier") UUID dossier);
}
