package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

/**
 * Les codes de protocole et de questionnaire que possèdent d'autres établissements (critère 13.9; ADR-0090, ADR-0230,
 * ADR-0267), en JPQL, consommés par {@code CodesDesAutresEtablissements} seul, qui les lit sous le contournement
 * {@code VERIFICATION_D_UNICITE} : sous le cloisonnement, la base n'en rendrait aucun. Seuls des codes sortent, jamais
 * une ligne; c'est la seule lecture admise à comparer l'établissement par une inégalité
 * ({@code GardesInterEtablissementsArchitectureTest}).
 */
public interface CodesDesAutresEtablissementsRepository extends Repository<ProtocoleVersionJpa, UUID> {

    @Transactional(readOnly = true)
    @Query("""
            select p.code from ProtocoleVersionJpa p where p.etablissement <> :etablissement
            union
            select b.code from ProtocoleBrouillonJpa b where b.etablissement <> :etablissement
            """)
    List<String> protocoles(@Param("etablissement") String etablissement);

    @Transactional(readOnly = true)
    @Query("select q.code from QuestionnaireBrouillonJpa q where q.etablissement <> :etablissement")
    List<String> questionnaires(@Param("etablissement") String etablissement);
}
