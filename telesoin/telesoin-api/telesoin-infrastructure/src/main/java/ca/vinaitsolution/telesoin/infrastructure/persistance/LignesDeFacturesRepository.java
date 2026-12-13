package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des lignes des factures de prestataires, consommé par {@link DepotFacturationJpa} et
 * {@link ServicesFacturesJpa}.
 */
public interface LignesDeFacturesRepository extends JpaRepository<LigneDeFactureJpa, LigneDeFactureJpa.Cle> {

    /** Une ligne facturée sur la période, sa facture et l'usager que son NAM désigne, s'il est inscrit. */
    record LigneFacturee(LigneDeFactureJpa ligne, FactureDePrestataireJpa facture, UUID usager) {
    }

    /** Un service offert de l'établissement : son code, et son code externe s'il en a un. */
    record ServiceOffert(UUID valeur, String code, String codeExterne) {
    }

    /** Une version de la fiche d'un prestataire : le nom qu'elle porte. */
    record NomDuPrestataire(UUID partenaire, String nom) {
    }

    List<LigneDeFactureJpa> findByFactureInOrderByFactureAscRangAsc(Collection<UUID> factures);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.LignesDeFacturesRepository$LigneFacturee(
                   l, f, u.identifiant)
              from LigneDeFactureJpa l join FactureDePrestataireJpa f on f.identifiant = l.facture
              left join UsagerJpa u on u.etablissement = l.etablissement and u.nam = l.nam
             where l.etablissement = :etablissement and l.jour between :du and :au
             order by l.jour, f.numero, l.rang
            """)
    List<LigneFacturee> facturees(@Param("etablissement") String etablissement, @Param("du") LocalDate du,
                                  @Param("au") LocalDate au);

    /** Les services offerts de l'établissement, auxquels se rapportent les codes de service des lignes. */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.LignesDeFacturesRepository$ServiceOffert(
                   v.id, v.code, v.codeExterne)
              from ValeurReferentielJpa v
             where v.etablissement = :etablissement and v.typeCle = 'service-offert'
            """)
    List<ServiceOffert> servicesOfferts(@Param("etablissement") String etablissement);

    /**
     * Les noms que portent, de version en version, les prestataires qui ont facturé sur la période : rangés par
     * version, la plus récente en dernier.
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.LignesDeFacturesRepository$NomDuPrestataire(
                   p.partenaire, p.nom)
              from VersionDePartenaireJpa p
             where p.etablissement = :etablissement and p.partenaire in (
                   select f.partenaire from LigneDeFactureJpa l
                     join FactureDePrestataireJpa f on f.identifiant = l.facture
                    where l.etablissement = :etablissement and l.jour between :du and :au)
             order by p.numero
            """)
    List<NomDuPrestataire> nomsDesPrestataires(@Param("etablissement") String etablissement,
                                               @Param("du") LocalDate du, @Param("au") LocalDate au);
}
