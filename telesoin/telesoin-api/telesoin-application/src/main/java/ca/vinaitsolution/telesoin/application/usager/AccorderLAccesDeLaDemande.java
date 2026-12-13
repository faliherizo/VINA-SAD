package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneesDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesDejaTraitee;
import ca.vinaitsolution.telesoin.domain.usager.DepotDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.OrigineDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * Ce que l'acceptation d'une demande d'accès accomplit (US-650, ADR-0244), qu'elle vienne de la concordance
 * automatique ou d'une intervenante : l'accord « portail » consigné, source « demande de l'usager », puis l'invitation
 * d'origine {@code DEMANDE_DE_L_USAGER} envoyée — le lien seul, au courriel <strong>inscrit à la fiche</strong>, jamais
 * à celui saisi. Aucun code de remise n'est remis : l'activation imposera le second facteur.
 *
 * <p>Tout ce qui ferait échouer l'invitation se vérifie avant d'écrire l'accord : compte déjà ouvert, invitation déjà
 * active, aucun courriel à la fiche, courriel ou adresse publique indisponibles. Les gardes de permission sont celles
 * de l'appelant ({@link GererLesDemandesDAcces}).
 */
public class AccorderLAccesDeLaDemande {

    private final Sources sources;
    private final Regles regles;
    private final RemettreLInvitation remettre;

    /** Ce que l'acceptation lit et écrit. */
    public record Sources(DepotDemandesDAcces demandes, DepotInvitationsAuPortailDeLUsager invitations,
                          DepotComptes comptes) {
    }

    /** Ce qui la décide : l'accord à consigner, le consentement à relire, la durée, l'aléa et l'horloge. */
    public record Regles(AccordDeLaDemande accord, ConsentementAuPortail consentement, DureesDesInvitations durees,
                         AleaDesInvitations alea, Clock horloge) {
    }

    public AccorderLAccesDeLaDemande(Sources sources, Regles regles, RemettreLInvitation remettre) {
        this.sources = sources;
        this.regles = regles;
        this.remettre = remettre;
    }

    /** Accepte la demande pour cette fiche : accord, invitation envoyée, demande acceptée. */
    public VueInvitation accorder(ContexteAutorisation contexte, Usager fiche, DemandeDAccesAuPortail demande) {
        Instant maintenant = regles.horloge().instant();
        exigerInvitable(contexte, fiche, demande, maintenant);
        regles.accord().consigner(contexte, fiche.identifiant());
        regles.consentement().exigerAccorde(contexte.etablissement(), fiche.identifiant());
        InvitationEmise emise = emettre(contexte, fiche, maintenant);
        remettre.remettreLeLienDeLaDemande(contexte.etablissement(), demande.saisie().langue(),
                CoordonneesDeRemise.deLaFiche(fiche), emise);
        sources.invitations().enregistrer(emise.invitation());
        demande.accepter(fiche.identifiant(), contexte.identifiantUtilisateur(), maintenant);
        sources.demandes().enregistrer(demande);
        return VueInvitation.de(emise.invitation(), maintenant);
    }

    private void exigerInvitable(ContexteAutorisation contexte, Usager fiche, DemandeDAccesAuPortail demande,
                                 Instant maintenant) {
        if (!demande.estEnAttenteA(maintenant)) {
            throw new DemandeDAccesDejaTraitee();
        }
        AccesAuPortail.exigerAucunCompte(sources.comptes(), contexte, fiche.identifiant());
        InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(
                sources.invitations().deLaFiche(contexte, fiche.identifiant()), maintenant);
        remettre.exigerLeLienDeLaDemandePossible(CoordonneesDeRemise.deLaFiche(fiche));
    }

    private InvitationEmise emettre(ContexteAutorisation contexte, Usager fiche, Instant maintenant) {
        return InvitationAuPortailDeLUsager.emettre(new InvitationAuPortailDeLUsager.Destination(fiche.identifiant(),
                contexte.etablissement(), Optional.empty()), new InvitationAuPortailDeLUsager.Emission(
                contexte.identifiantUtilisateur(), maintenant, regles.durees().retenue(contexte.etablissement())),
                OrigineDeLInvitation.DEMANDE_DE_L_USAGER, regles.alea());
    }
}
