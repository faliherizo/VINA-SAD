package ca.vinaitsolution.telesoin.infrastructure.persistance;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

/** Dépôt Spring Data des invitations au portail partenaire, consommé par {@link DepotInvitationsAuPortailJpa} seul. */
public interface InvitationsAuPortailRepository extends JpaRepository<InvitationAuPortailJpa, UUID> {
}
