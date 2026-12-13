package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.servicerendu.LienDeConsultation;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des liens entre occurrences et consultations, consommé par {@link DepotLiensDeConsultationJpa}. */
public interface LiensDeConsultationRepository extends JpaRepository<LienDeConsultationJpa, LienDeConsultationJpa.Cle> {

    List<LienDeConsultationJpa> findByEtablissementAndOccurrenceOrderByRelieLeAscConsultationAsc(String etablissement,
                                                                                               UUID occurrence);

    /**
     * Relie l'occurrence à la consultation, sauf si elles le sont déjà : le premier lien fait foi, même entre deux
     * liaisons simultanées ({@code on conflict do nothing} sur PostgreSQL; refus de la clé compté zéro sur SQL Server).
     *
     * @return 1 si le lien est inscrit, 0 s'il l'était déjà
     */
    @Modifying
    @Query("""
            insert into LienDeConsultationJpa (occurrence, consultation, etablissement, reliePar, relieLe)
            values (:#{#lien.occurrence()}, :#{#lien.consultation()}, :#{#lien.etablissement().code()},
                    :#{#lien.par()}, :#{#lien.le()})
            on conflict do nothing
            """)
    int lier(@Param("lien") LienDeConsultation lien);
}
