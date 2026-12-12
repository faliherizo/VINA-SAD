package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Invitations au portail en mémoire (US-642), cloisonnées comme le dépôt JPA. Copiées à l'écriture et à la lecture :
 * une révocation appliquée en mémoire mais non écrite laisserait le lien valoir, sans qu'aucun essai le voie.
 */
public final class InvitationsAuPortailDeLUsagerEnMemoire implements DepotInvitationsAuPortailDeLUsager {

    public final List<InvitationAuPortailDeLUsager> contenu = new ArrayList<>();

    @Override
    public void enregistrer(InvitationAuPortailDeLUsager invitation) {
        contenu.removeIf(existante -> existante.identifiant().equals(invitation.identifiant()));
        contenu.add(copie(invitation));
    }

    @Override
    public Optional<InvitationAuPortailDeLUsager> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return contenu.stream().filter(invitation -> invitation.identifiant().equals(identifiant))
                .filter(invitation -> invitation.etablissement().equals(contexte.etablissement()))
                .findFirst().map(InvitationsAuPortailDeLUsagerEnMemoire::copie);
    }

    @Override
    public List<InvitationAuPortailDeLUsager> deLaFiche(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return contenu.stream().filter(invitation -> invitation.usager().equals(usager))
                .filter(invitation -> invitation.etablissement().equals(contexte.etablissement()))
                .sorted(Comparator.comparing((InvitationAuPortailDeLUsager invitation) -> invitation.cycle().emiseA())
                        .reversed())
                .map(InvitationsAuPortailDeLUsagerEnMemoire::copie).toList();
    }

    @Override
    public Optional<InvitationAuPortailDeLUsager> verrouilleePourLActivation(EmpreinteDeSecret jeton) {
        return contenu.stream().filter(invitation -> invitation.secrets().jeton().equals(jeton)).findFirst()
                .map(InvitationsAuPortailDeLUsagerEnMemoire::copie);
    }

    @Override
    public Optional<InvitationAuPortailDeLUsager> ayantOuvertLeCompte(String identifiantDeConnexion) {
        return contenu.stream().filter(invitation -> identifiantDeConnexion.equals(invitation.activation().compteOuvert()))
                .findFirst().map(InvitationsAuPortailDeLUsagerEnMemoire::copie);
    }

    private static InvitationAuPortailDeLUsager copie(InvitationAuPortailDeLUsager invitation) {
        return InvitationAuPortailDeLUsager.reconstituer(invitation.identifiant(),
                new InvitationAuPortailDeLUsager.Destination(invitation.usager(), invitation.etablissement(),
                        invitation.proche()), invitation.secrets(), invitation.cycle(), invitation.activation());
    }
}
