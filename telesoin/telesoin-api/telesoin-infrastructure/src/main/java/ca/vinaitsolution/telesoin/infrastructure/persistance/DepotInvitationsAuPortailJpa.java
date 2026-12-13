package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotInvitationsAuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.InvitationAuPortail;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Invitations au portail partenaire et les avis qu'elles signalaient (critère 8.6; ADR-0059, Liquibase 103;
 * ADR-0229), en ajout seul.
 */
@Repository
public class DepotInvitationsAuPortailJpa implements DepotInvitationsAuPortail {

    private final InvitationsAuPortailRepository invitations;
    private final AvisDInvitationsAuPortailRepository avis;

    public DepotInvitationsAuPortailJpa(InvitationsAuPortailRepository invitations,
                                        AvisDInvitationsAuPortailRepository avis) {
        this.invitations = invitations;
        this.avis = avis;
    }

    @Override
    @Transactional
    public void consigner(InvitationAuPortail invitation) {
        invitations.saveAndFlush(InvitationAuPortailJpa.de(invitation));
        avis.saveAll(invitation.avis().stream().map(un -> AvisDInvitationAuPortailJpa.de(invitation, un)).toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Set<InvitationAuPortail.CleDAvis> signales(IdentifiantEtablissement etablissement, UUID partenaire) {
        return avis.signales(etablissement.code(), partenaire).stream().map(AvisDInvitationAuPortailJpa::versDomaine)
                .collect(Collectors.toSet());
    }
}
