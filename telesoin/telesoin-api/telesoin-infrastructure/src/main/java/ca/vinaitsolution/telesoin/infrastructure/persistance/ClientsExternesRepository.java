package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des clients de l'API d'échange externe, consommé par {@link DepotClientsExternesJpa} seul. */
public interface ClientsExternesRepository extends JpaRepository<ClientExterneJpa, UUID> {

    /** Un client et sa révocation, s'il en a une. */
    record ClientLu(ClientExterneJpa client, RevocationDeClientExterneJpa revocation) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ClientsExternesRepository$ClientLu(c, r)
              from ClientExterneJpa c left join RevocationDeClientExterneJpa r on r.client = c.identifiant
             where c.etablissement = :etablissement
             order by c.enregistreLe desc, c.rang desc
            """)
    List<ClientLu> deLEtablissement(@Param("etablissement") String etablissement);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ClientsExternesRepository$ClientLu(c, r)
              from ClientExterneJpa c left join RevocationDeClientExterneJpa r on r.client = c.identifiant
             where c.etablissement = :etablissement and c.identifiant = :identifiant
            """)
    List<ClientLu> client(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.ClientsExternesRepository$ClientLu(c, r)
              from ClientExterneJpa c left join RevocationDeClientExterneJpa r on r.client = c.identifiant
             where c.identifiantDeClient = :client
            """)
    List<ClientLu> parIdentifiantDeClient(@Param("client") String client);

    boolean existsByIdentifiantDeClient(String identifiantDeClient);
}
