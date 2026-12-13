package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.Fil;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des archivages de fils d'échanges, consommé par {@link DepotEchangesJpa} seul. */
public interface ArchivagesDeFilsRepository extends JpaRepository<ArchivageDeFilDEchangeJpa, UUID> {

    /**
     * Archive le fil, sauf s'il l'est déjà : le premier archivage fait foi. Un archivage connu est lu, pas réinséré;
     * {@link #inserer} départage deux archivages simultanés.
     */
    default int archiver(Fil archive, String par) {
        return existsById(archive.identifiant()) ? 0 : inserer(archive, par);
    }

    /**
     * Insère l'archivage, sauf si un archivage simultané vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si l'archivage est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into ArchivageDeFilDEchangeJpa (fil, etablissement, archivePar, archiveLe)
            values (:#{#archive.identifiant()}, :#{#archive.etablissement().code()}, :par,
                    :#{#archive.archiveLe().orElseThrow()})
            on conflict do nothing
            """)
    int inserer(@Param("archive") Fil archive, @Param("par") String par);
}
