package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des services déclarés par les partenaires, consommé par {@link DepotServicesDeclaresJpa} et
 * {@link ServicesDeclaresReconnusJpa}.
 */
public interface ServicesDeclaresRepository extends JpaRepository<ServiceDeclareJpa, UUID> {

    /** Un service déclaré et la décision prise sur lui, s'il y en a une. */
    record ServiceLu(ServiceDeclareJpa service, DecisionSurServiceDeclareJpa decision) {
    }

    /** Un service déclaré reconnu, sous le service de son mandat. */
    record Reconnu(UUID usager, UUID service, LocalDate rendu, int dureeMinutes) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ServicesDeclaresRepository$ServiceLu(s, d)
              from ServiceDeclareJpa s left join DecisionSurServiceDeclareJpa d on d.service = s.identifiant
             where s.etablissement = :etablissement and s.identifiant = :service
            """)
    List<ServiceLu> service(@Param("etablissement") String etablissement, @Param("service") UUID service);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ServicesDeclaresRepository$ServiceLu(s, d)
              from ServiceDeclareJpa s left join DecisionSurServiceDeclareJpa d on d.service = s.identifiant
             where s.etablissement = :etablissement and s.mandat in :mandats
             order by s.declareLe desc, s.identifiant
            """)
    List<ServiceLu> desMandats(@Param("etablissement") String etablissement,
                               @Param("mandats") Collection<UUID> mandats);

    /**
     * Les services que le prestataire a déclarés hors plan et qui sont reconnus, rendus sur la période, sous le service
     * du mandat; un service rattaché au service rendu d'une occurrence n'y figure plus (ADR-0135).
     */
    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ServicesDeclaresRepository$Reconnu(s.usager, m.service, s.rendu, s.dureeMinutes)
              from ServiceDeclareJpa s join DecisionSurServiceDeclareJpa d on d.service = s.identifiant
              join MandatJpa m on m.identifiant = s.mandat
             where s.etablissement = :etablissement and s.partenaire = :partenaire and d.reconnu = true
               and s.rendu between :du and :au
               and not exists (select 1 from RattachementDeServiceDeclareJpa r where r.service = s.identifiant)
             order by s.rendu
            """)
    List<Reconnu> reconnus(@Param("etablissement") String etablissement, @Param("partenaire") UUID partenaire,
                           @Param("du") LocalDate du, @Param("au") LocalDate au);
}
