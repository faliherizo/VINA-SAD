package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.usager.EvaluationRsipa;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des évaluations du RSIPA versées au dossier, consommé par {@link DepotEvaluationsRsipaJpa} seul. */
public interface EvaluationsRsipaRepository extends JpaRepository<EvaluationRsipaJpa, UUID> {

    boolean existsByEtablissementAndEmpreinte(String etablissement, String empreinte);

    List<EvaluationRsipaJpa> findByEtablissementAndUsagerOrderByEvalueeLeDescImporteeLeDescIdentifiantAsc(
            String etablissement, UUID usager);

    @Query("select e.empreinte from EvaluationRsipaJpa e where e.etablissement = :etablissement and e.empreinte in :empreintes")
    List<String> empreintesVersees(@Param("etablissement") String etablissement,
                                   @Param("empreintes") Collection<String> empreintes);

    /**
     * Verse l'évaluation, sauf si l'établissement a déjà son empreinte : un second versement est sans effet, même
     * concurrent. Une empreinte connue est lue, pas réinsérée (aucune ligne {@code ERROR} au journal de SQL Server);
     * seuls deux versements simultanés passent la lecture ensemble, et {@link #inserer} les départage.
     *
     * @return 1 si l'évaluation est versée, 0 si elle l'était déjà
     */
    default int verser(EvaluationRsipa evaluation) {
        return existsByEtablissementAndEmpreinte(evaluation.etablissement().code(),
                evaluation.provenance().empreinte()) ? 0 : inserer(evaluation);
    }

    /**
     * Insère l'évaluation, sauf si un versement simultané vient d'inscrire son empreinte ({@code on conflict do nothing}
     * sur PostgreSQL; refus de l'unicité compté zéro sur SQL Server).
     *
     * @return 1 si l'évaluation est insérée, 0 si elle l'était déjà
     */
    @Modifying
    @Query("""
            insert into EvaluationRsipaJpa (identifiant, etablissement, usager, evalueeLe, profilIsoSmaf, scoreSmaf,
                                            typeEvaluation, numeroEvaluation, sommaireOemc, empreinte, nomDuFichier,
                                            empreinteDuFichier, ligne, versionDuFormat, importeePar, importeeLe)
            values (:#{#evaluation.identifiant()}, :#{#evaluation.etablissement().code()},
                    :#{#evaluation.usager().valeur()}, :#{#evaluation.contenu().evalueeLe()},
                    :#{#evaluation.contenu().profil().rang()}, :#{#evaluation.contenu().score().orElse(null)?.valeur()},
                    :#{#evaluation.contenu().precisions().type().orElse(null)},
                    :#{#evaluation.contenu().precisions().numero().orElse(null)},
                    :#{#evaluation.contenu().precisions().sommaire().orElse(null)},
                    :#{#evaluation.provenance().empreinte()}, :#{#evaluation.provenance().origine().nomDuFichier()},
                    :#{#evaluation.provenance().origine().empreinteDuFichier()},
                    :#{#evaluation.provenance().origine().ligne()},
                    :#{#evaluation.provenance().origine().versionDuFormat()},
                    :#{#evaluation.provenance().importePar()}, :#{#evaluation.provenance().importeLe()})
            on conflict do nothing
            """)
    int inserer(@Param("evaluation") EvaluationRsipa evaluation);
}
