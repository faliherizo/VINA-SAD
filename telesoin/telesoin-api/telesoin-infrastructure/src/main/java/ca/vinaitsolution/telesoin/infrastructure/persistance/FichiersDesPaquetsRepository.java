package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des fichiers des paquets de données, consommé par {@link DepotPaquetsDeDonneesJpa} seul. */
public interface FichiersDesPaquetsRepository extends JpaRepository<FichierDuPaquetJpa, FichierDuPaquetJpa.Cle> {

    /**
     * Les fichiers de tous les paquets de l'établissement, par sous-requête plutôt que par liste d'identifiants (limite
     * de 2 100 paramètres de SQL Server), dans l'ordre des noms.
     */
    @Query("""
            select f from FichierDuPaquetJpa f
             where f.paquet in (select p.id from PaquetDeDonneesJpa p where p.etablissement = :etablissement)
             order by f.paquet, f.nom
            """)
    List<FichierDuPaquetJpa> deLEtablissement(@Param("etablissement") String etablissement);
}
