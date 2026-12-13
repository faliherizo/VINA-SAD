package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des factures de prestataires, consommé par {@link DepotFacturationJpa} seul. */
public interface FacturesDePrestatairesRepository extends JpaRepository<FactureDePrestataireJpa, UUID> {

    /** L'en-tête d'une facture et la décision prise sur elle, s'il y en a une. */
    record EnteteLue(FactureDePrestataireJpa facture, DecisionSurFactureJpa decision) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FacturesDePrestatairesRepository$EnteteLue(
                   f, d)
              from FactureDePrestataireJpa f left join DecisionSurFactureJpa d on d.facture = f.identifiant
             where f.etablissement = :etablissement and f.identifiant = :facture
            """)
    List<EnteteLue> facture(@Param("etablissement") String etablissement, @Param("facture") UUID facture);

    /** Les factures les plus récemment reçues de l'établissement. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FacturesDePrestatairesRepository$EnteteLue(
                   f, d)
              from FactureDePrestataireJpa f left join DecisionSurFactureJpa d on d.facture = f.identifiant
             where f.etablissement = :etablissement
             order by f.recueLe desc, f.identifiant
            """)
    List<EnteteLue> recentes(@Param("etablissement") String etablissement, Limit limite);

    /** Les factures les plus récemment reçues de ce prestataire. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.FacturesDePrestatairesRepository$EnteteLue(
                   f, d)
              from FactureDePrestataireJpa f left join DecisionSurFactureJpa d on d.facture = f.identifiant
             where f.etablissement = :etablissement and f.partenaire = :partenaire
             order by f.recueLe desc, f.identifiant
            """)
    List<EnteteLue> recentesDuPrestataire(@Param("etablissement") String etablissement,
                                          @Param("partenaire") UUID partenaire, Limit limite);
}
