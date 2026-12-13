package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.LienDAppel;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des liens entre occurrences et appels, consommé par {@link AppelsDesOccurrencesJpa} seul. */
public interface LiensDAppelRepository extends JpaRepository<LienAppelOccurrenceJpa, LienAppelOccurrenceJpa.Cle> {

    List<LienAppelOccurrenceJpa> findByEtablissementAndOccurrenceOrderByRelieLeAscAppelAsc(String etablissement,
                                                                                          UUID occurrence);

    /**
     * Relie l'occurrence à l'appel, sauf s'ils le sont déjà : le premier lien fait foi, même entre deux liaisons
     * simultanées. Un lien connu est lu par sa clé, pas réinséré (aucune ligne {@code ERROR} au journal de SQL Server);
     * seules deux liaisons simultanées passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si le lien est inscrit, 0 s'il l'était déjà
     */
    default int lier(LienDAppel lien) {
        return existsById(new LienAppelOccurrenceJpa.Cle(lien.occurrence(), lien.appel())) ? 0 : inserer(lien);
    }

    /**
     * Insère le lien, sauf si une liaison simultanée vient de l'inscrire ({@code on conflict do nothing} sur
     * PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si le lien est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into LienAppelOccurrenceJpa (occurrence, appel, etablissement, reliePar, relieLe)
            values (:#{#lien.occurrence()}, :#{#lien.appel()}, :#{#lien.etablissement().code()}, :#{#lien.par()},
                    :#{#lien.le()})
            on conflict do nothing
            """)
    int inserer(@Param("lien") LienDAppel lien);
}
