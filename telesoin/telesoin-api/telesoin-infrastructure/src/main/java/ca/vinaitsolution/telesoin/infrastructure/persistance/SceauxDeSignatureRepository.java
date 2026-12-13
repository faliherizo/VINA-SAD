package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des sceaux des actes de signature, en ajout seul, consommé par {@link DepotSceauxDeSignatureJpa}. */
public interface SceauxDeSignatureRepository extends JpaRepository<SceauDeSignatureJpa, UUID> {

    /** Les sceaux des actes de ce dossier. */
    @Query("""
            select s from SceauDeSignatureJpa s
            where s.etablissement = :etablissement
              and s.acteDeSignature in (select a.identifiant from ActeDeSignatureJpa a where a.documentSigne = :dossier)
            """)
    List<SceauDeSignatureJpa> duDossier(@Param("etablissement") String etablissement, @Param("dossier") UUID dossier);
}
