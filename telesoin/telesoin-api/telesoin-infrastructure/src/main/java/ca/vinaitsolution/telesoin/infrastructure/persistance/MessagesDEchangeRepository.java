package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Dépôt Spring Data des messages d'échange, consommé par {@link DepotEchangesJpa} seul. */
public interface MessagesDEchangeRepository extends JpaRepository<MessageDEchangeJpa, UUID> {

    /** Un message et sa suppression, s'il est supprimé. */
    record MessageLu(MessageDEchangeJpa message, SuppressionDeMessageDEchangeJpa suppression) {
    }

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.MessagesDEchangeRepository$MessageLu(m, s)
              from MessageDEchangeJpa m left join SuppressionDeMessageDEchangeJpa s on s.message = m.identifiant
             where m.etablissement = :etablissement and m.fil = :fil
             order by m.envoyeLe, m.identifiant
            """)
    List<MessageLu> duFil(@Param("etablissement") String etablissement, @Param("fil") UUID fil);

    @Query("""
            select new ca.vinaitsolution.telesoin.infrastructure.persistance.MessagesDEchangeRepository$MessageLu(m, s)
              from MessageDEchangeJpa m left join SuppressionDeMessageDEchangeJpa s on s.message = m.identifiant
             where m.etablissement = :etablissement and m.identifiant = :identifiant
            """)
    List<MessageLu> message(@Param("etablissement") String etablissement, @Param("identifiant") UUID identifiant);
}
