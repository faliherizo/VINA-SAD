package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Dépôt Spring Data des avis signalés par les invitations au portail partenaire, consommé par
 * {@link DepotInvitationsAuPortailJpa} seul.
 */
public interface AvisDInvitationsAuPortailRepository
        extends JpaRepository<AvisDInvitationAuPortailJpa, AvisDInvitationAuPortailJpa.Cle> {

    /** Les avis que les invitations remises à ce partenaire lui ont signalés. */
    @Query("""
            select a from AvisDInvitationAuPortailJpa a
              join InvitationAuPortailJpa i on i.identifiant = a.invitation
             where i.etablissement = :etablissement and i.partenaire = :partenaire and i.remise = true
            """)
    List<AvisDInvitationAuPortailJpa> signales(@Param("etablissement") String etablissement,
                                               @Param("partenaire") UUID partenaire);
}
