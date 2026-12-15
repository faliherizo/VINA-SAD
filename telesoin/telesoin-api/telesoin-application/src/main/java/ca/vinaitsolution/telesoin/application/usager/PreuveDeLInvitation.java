package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.identite.JournalDesAuthentifications;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EmpreinteDeSecret;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.PreuveDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;

/**
 * La preuve d'une invitation au portail — le lien, le code de remise, la date de naissance de la fiche —, vérifiée de
 * la même façon pour les deux voies d'activation : le mot de passe (US-643) et l'identité numérique (US-649,
 * ADR-0264).
 *
 * <p>À appeler dans l'unité de l'activation : l'invitation est lue verrouillée. Un jeton inconnu compare quand même le
 * code à un leurre, pour que le temps de réponse ne dise rien; un essai faux sur une invitation active est compté et
 * écrit même refusé, le cinquième la révoque. Rien n'est consommé ici.
 */
final class PreuveDeLInvitation {

    /** Empreinte comparée quand le jeton est inconnu : le code est vérifié comme s'il y avait une invitation. */
    private static final EmpreinteDeSecret LEURRE = EmpreinteDeSecret.de("activation:leurre");

    private final DepotInvitationsAuPortailDeLUsager invitations;
    private final DepotUsagers usagers;
    private final JournalDesAuthentifications journal;
    private final Clock horloge;

    /** L'invitation dont la preuve concorde, et la fiche à laquelle elle mène. */
    record Verifiee(InvitationAuPortailDeLUsager invitation, Usager fiche) {
    }

    PreuveDeLInvitation(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers,
                        JournalDesAuthentifications journal, Clock horloge) {
        this.invitations = invitations;
        this.usagers = usagers;
        this.journal = journal;
        this.horloge = horloge;
    }

    /** L'invitation vérifiée, ou rien pour toute preuve refusée; {@code voie} est celle que le journal consigne. */
    Optional<Verifiee> verifier(EmpreinteDeSecret jeton, PreuveDeRemise preuve, String voie) {
        Optional<InvitationAuPortailDeLUsager> trouvee = invitations.verrouilleePourLActivation(jeton);
        if (trouvee.isEmpty()) {
            preuve.code().correspondA(LEURRE, new UUID(0, 0));
            journal.compteInconnu(jeton.hexadecimal(), voie, "aucune invitation ouverte pour ce jeton");
            return Optional.empty();
        }
        InvitationAuPortailDeLUsager invitation = trouvee.get();
        Optional<Usager> fiche = usagers.parIdentifiant(ContexteAutorisation.systeme(invitation.etablissement()),
                invitation.usager());
        boolean acceptee = invitation.tenterLActivation(preuve, fiche.map(Usager::dateDeNaissance).orElse(null),
                horloge.instant());
        if (!acceptee) {
            invitations.enregistrer(invitation);
            journal.refus(invitation.etablissement(), "invitation " + invitation.identifiant(),
                    voie + " : preuve refusée ou invitation close");
            return Optional.empty();
        }
        return Optional.of(new Verifiee(invitation, fiche.orElseThrow()));
    }
}
