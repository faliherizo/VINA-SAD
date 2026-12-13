package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/**
 * Dépôt Spring Data des demandes de soutien, consommé par {@link BilletterieJpa} seul. Chaque liste est rangée de la
 * plus récente à la plus ancienne, puis par numéro (unique) : un ordre total, le même sur chaque SGBD.
 */
public interface BilletsDeSoutienRepository extends JpaRepository<BilletDeSoutienJpa, UUID> {

    boolean existsByNumero(String numero);

    List<BilletDeSoutienJpa> findByEtablissementOrderByOuvertADescNumeroDesc(String etablissement);

    List<BilletDeSoutienJpa> findByIncidentEmpreinteOrderByOuvertADescNumeroDesc(String empreinte);

    List<BilletDeSoutienJpa> findByOuvertABetweenOrderByOuvertADescNumeroDesc(Instant debut, Instant fin);

    /*
     * Une demande est fermée quand sa dernière fermeture suit sa dernière réouverture : après une fermeture, seule une
     * réouverture change son état (les faits de la supervision ne le changent pas).
     */
    @Query("""
            select b from BilletDeSoutienJpa b
            where coalesce((select max(f.rang) from EvenementDeBilletJpa f
                            where f.billet = b.identifiant and f.nature = 'FERMETURE'), -1)
                < coalesce((select max(r.rang) from EvenementDeBilletJpa r
                            where r.billet = b.identifiant and r.nature = 'REOUVERTURE'), 0)
            order by b.ouvertA desc, b.numero desc
            """)
    List<BilletDeSoutienJpa> nonFermees();
}
