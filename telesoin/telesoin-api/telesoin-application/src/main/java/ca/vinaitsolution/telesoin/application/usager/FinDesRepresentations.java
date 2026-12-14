package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.consentement.DepotConsentements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotRepresentations;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.GesteDuPersonnel;
import ca.vinaitsolution.telesoin.domain.usager.MotifDeFinDeRepresentation;
import ca.vinaitsolution.telesoin.domain.usager.Representation;

/**
 * Mettre fin à une représentation, et à ce qu'elle tient (US-646, ADR-0263) : son consentement de portée
 * « représentation » est révoqué, avec effet immédiat sur l'accès au dossier; l'invitation qui l'ouvrirait, si elle
 * attend encore, est révoquée. Partagé par le geste de l'équipe et par le traitement quotidien.
 */
final class FinDesRepresentations {

    /** Le motif de révocation que le consentement retient : la fin de la représentation, et pourquoi. */
    static final String MOTIF_DE_REVOCATION = "fin de la représentation : ";

    private final DepotRepresentations representations;
    private final DepotConsentements consentements;
    private final DepotInvitationsAuPortailDeLUsager invitations;

    FinDesRepresentations(DepotRepresentations representations, DepotConsentements consentements,
                          DepotInvitationsAuPortailDeLUsager invitations) {
        this.representations = representations;
        this.consentements = consentements;
        this.invitations = invitations;
    }

    void terminer(ContexteAutorisation contexte, Representation representation, MotifDeFinDeRepresentation motif,
                  GesteDuPersonnel geste) {
        representation.terminer(motif, geste);
        Representation.Lien lien = representation.lien();
        lien.consentement().flatMap(identifiant -> consentements.parIdentifiant(contexte, identifiant))
                .filter(consentement -> consentement.estActifA(geste.le()))
                .ifPresent(consentement -> {
                    consentement.revoquer(MOTIF_DE_REVOCATION + motif.name(), geste.le());
                    consentements.enregistrer(consentement);
                });
        if (lien.compte().isEmpty()) {
            lien.invitation().flatMap(identifiant -> invitations.parIdentifiant(contexte, identifiant))
                    .filter(invitation -> invitation.etatA(geste.le()) == EtatDeLInvitation.ACTIVE)
                    .ifPresent(invitation -> {
                        invitation.revoquer(geste.par(), geste.le());
                        invitations.enregistrer(invitation);
                    });
        }
        representations.enregistrer(representation);
    }
}
