package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSCPropose;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des faits reçus d'I-CLSC, consommé par {@link DepotFaitsICLSCJpa} seul. */
public interface FaitsRecusDICLSCRepository extends JpaRepository<FaitRecuDICLSCJpa, UUID> {

    /** Un fait et sa décision, s'il est décidé. */
    record FaitLu(FaitRecuDICLSCJpa fait, DecisionSurFaitICLSCJpa decision) {
    }

    /** La lecture commune : un fait et sa décision. */
    String LECTURE = """
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FaitsRecusDICLSCRepository$FaitLu(f, d)
              from FaitRecuDICLSCJpa f left join DecisionSurFaitICLSCJpa d on d.fait = f.identifiant
             where f.etablissement = :etablissement
            """;

    boolean existsByEtablissementAndCle(String etablissement, String cle);

    /**
     * Propose le fait, sauf si l'établissement a déjà reçu sa clé : le premier fait foi, même entre deux réceptions
     * simultanées. Une clé connue est lue, pas réinsérée (aucune ligne {@code ERROR} au journal de SQL Server); seules
     * deux réceptions simultanées passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si le fait est proposé, 0 s'il l'était déjà
     */
    default int proposer(FaitICLSCPropose propose) {
        return existsByEtablissementAndCle(propose.etablissement().code(), propose.fait().cle()) ? 0 : inserer(propose);
    }

    /**
     * Insère le fait, sauf si une réception simultanée vient d'inscrire sa clé ({@code on conflict do nothing} sur
     * PostgreSQL; refus de l'unicité compté zéro sur SQL Server).
     *
     * @return 1 si le fait est inséré, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into FaitRecuDICLSCJpa (identifiant, etablissement, usager, cle, nature, identifiantICLSC, objet,
                                           survenu, codeDeService, detail, lot, recuLe)
            values (:#{#propose.identifiant()}, :#{#propose.etablissement().code()}, :#{#propose.usager().valeur()},
                    :#{#propose.fait().cle()}, :#{#propose.fait().nature().name()},
                    :#{#propose.fait().identifiantICLSC()}, :#{#propose.fait().objet()}, :#{#propose.fait().survenu()},
                    :#{#propose.fait().codeDeService()}, :#{#propose.fait().detail()}, :#{#propose.lot()},
                    :#{#propose.recuLe()})
            on conflict do nothing
            """)
    int inserer(@Param("propose") FaitICLSCPropose propose);

    @Query(LECTURE + " and f.identifiant = :identifiant")
    List<FaitLu> parIdentifiant(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);

    /** Les faits à décider, du plus ancien au plus récent. */
    @Query(LECTURE + " and d.fait is null order by f.recuLe, f.survenu, f.identifiant")
    List<FaitLu> aDecider(@Param("etablissement") String etablissement, Limit limite);

    /** Tous les faits, ceux à décider d'abord, puis du plus récent au plus ancien. */
    @Query(LECTURE + """
             order by case when d.fait is null then 0 else 1 end, f.recuLe desc, f.survenu desc, f.identifiant
            """)
    List<FaitLu> recents(@Param("etablissement") String etablissement, Limit limite);
}
