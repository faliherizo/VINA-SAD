package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des changements de situation, consommé par {@link DepotChangementsDeSituationJpa} seul. */
public interface ChangementsDeSituationRepository extends JpaRepository<ChangementDeSituationJpa, UUID> {

    /** Un changement, le type du message qui l'a dit, et ce qui l'a suivi s'il y a lieu. */
    record ChangementLu(ChangementDeSituationJpa changement, String typeDeMessage, DecisionSurChangementJpa decision,
                        AnnulationDeChangementJpa annulation, PriseEnActeDAnnulationJpa acte) {
    }

    /** La lecture commune : un changement et ce qui l'a suivi. */
    String LECTURE = """
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ChangementsDeSituationRepository$ChangementLu(
                       c, m.typeDeMessage, d, a, p)
              from ChangementDeSituationJpa c
              left join DecisionSurChangementJpa d on d.changement = c.identifiant
              left join MessageDInterfaceCiteJpa m on m.identifiant = c.message
              left join AnnulationDeChangementJpa a on a.changement = c.identifiant
              left join PriseEnActeDAnnulationJpa p on p.changement = c.identifiant
             where c.etablissement = :etablissement
            """;

    /** Pas décidé, ou annulé sans prise en acte : la même règle que {@code ChangementDeSituation.estADecider}. */
    String A_DECIDER = "(a.changement is null and d.changement is null or a.changement is not null and p.changement is null)";

    @Query(LECTURE + " and c.identifiant = :identifiant")
    List<ChangementLu> parIdentifiant(@Param("etablissement") String etablissement,
                                      @Param("identifiant") UUID identifiant);

    /** Les changements non annulés de l'usager, dits par cette source et par ce type de message, du plus récent. */
    @Query(LECTURE + """
               and c.usager = :usager and c.source = :source and m.typeDeMessage = :type and a.changement is null
             order by c.signaleLe desc, c.identifiant
            """)
    List<ChangementLu> annulables(@Param("etablissement") String etablissement, @Param("usager") UUID usager,
                                  @Param("source") String source, @Param("type") String typeDeMessage);

    /** Les changements à décider, du plus ancien au plus récent. */
    @Query(LECTURE + " and " + A_DECIDER + " order by c.signaleLe, c.identifiant")
    List<ChangementLu> aDecider(@Param("etablissement") String etablissement, Limit limite);

    /** Tous les changements, ceux à décider d'abord, puis du plus récent au plus ancien. */
    @Query(LECTURE + " order by case when " + A_DECIDER + " then 1 else 0 end desc, c.signaleLe desc, c.identifiant")
    List<ChangementLu> recents(@Param("etablissement") String etablissement, Limit limite);
}
