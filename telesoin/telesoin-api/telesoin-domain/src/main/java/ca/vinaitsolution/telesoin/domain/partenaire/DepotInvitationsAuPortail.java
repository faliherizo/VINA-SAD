package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Set;
import java.util.UUID;

/** Invitations au portail partenaire (critère 8.6, ADR-0059, Liquibase 103), en ajout seul. */
public interface DepotInvitationsAuPortail {

    /** Consigne l'invitation, remise ou non, avec les avis qu'elle signalait. */
    void consigner(InvitationAuPortail invitation);

    /** Les avis que des invitations remises à ce partenaire ont déjà signalés. */
    Set<InvitationAuPortail.CleDAvis> signales(IdentifiantEtablissement etablissement, UUID partenaire);
}
