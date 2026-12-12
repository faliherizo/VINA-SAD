package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerDejaOuvert;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;

/**
 * « Inviter au portail » (US-642, ADR-0244) : le geste du personnel qui émet l'invitation à usage unique de l'usager,
 * ou celle d'un nouveau proche aidant qu'il désigne. Aucun compte ne s'ouvre ici — il s'ouvrira à l'activation
 * (US-643) —, et le jeton comme le code ne sont rendus qu'une fois, à qui fait le geste.
 *
 * <p>L'usager : sa fiche, la finalité « portail » accordée, aucun compte actif ni aucune invitation active. Un proche :
 * sa fiche, la permission des consentements en plus — le consentement de l'usager naîtra de l'activation, avec la
 * portée choisie ici —, et autant de proches que l'usager en désigne (décision du 2026-12-12).
 */
public class InviterAuPortail {

    /** L'adresse de la page d'activation; le jeton passe dans le fragment, que ni serveur ni journal ne reçoit. */
    public static final String ADRESSE_D_ACTIVATION = "/activation#jeton=";

    private final Sources sources;
    private final Regles regles;

    /** Ce que l'invitation lit et écrit. */
    public record Sources(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotComptes comptes,
                          ConsulterLesReferentiels referentiels) {
    }

    /** Ce qui la décide : le consentement « portail », la durée de l'établissement, l'aléa, l'horloge. */
    public record Regles(ConsentementAuPortail consentement, DureesDesInvitations durees, AleaDesInvitations alea,
                         Clock horloge) {
    }

    /** Le nouveau proche aidant et la portée du consentement que l'usager lui accorde. */
    public record CommandeProche(String nom, boolean consultation, boolean saisie, boolean notifications) {
    }

    /** L'invitation émise et ses deux secrets, montrés une seule fois. */
    public record InvitationRemise(VueInvitation invitation, String codeDeRemise, String lienDActivation) {
    }

    public InviterAuPortail(Sources sources, Regles regles) {
        this.sources = sources;
        this.regles = regles;
    }

    @Journalise(ActeJournalise.INVITER_AU_PORTAIL)
    public InvitationRemise inviterLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        AccesAuPortail.exigerLaPermission(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        regles.consentement().exigerAccorde(contexte.etablissement(), usager);
        exigerAucunCompte(contexte, usager);
        Instant maintenant = regles.horloge().instant();
        InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(sources.invitations().deLaFiche(contexte, usager),
                maintenant);
        return emettre(contexte, new InvitationAuPortailDeLUsager.Destination(usager, contexte.etablissement(),
                Optional.empty()), maintenant);
    }

    @Journalise(ActeJournalise.INVITER_AU_PORTAIL)
    public InvitationRemise inviterUnProche(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            CommandeProche commande) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        ProcheInvite proche = new ProcheInvite(commande.nom(),
                new PorteeConsentement(commande.consultation(), commande.saisie(), commande.notifications()),
                ProchesAidantsDuReferentiel.premierActif(sources.referentiels(), contexte.etablissement()));
        return emettre(contexte, new InvitationAuPortailDeLUsager.Destination(usager, contexte.etablissement(),
                Optional.of(proche)), regles.horloge().instant());
    }

    /** Le compte de l'usager porte l'UUID de sa fiche pour identité métier (ADR-0244). */
    private void exigerAucunCompte(ContexteAutorisation contexte, IdentifiantUsager usager) {
        boolean dejaOuvert = sources.comptes().deLEtablissement(contexte, contexte.etablissement()).stream()
                .anyMatch(compte -> compte.estActif() && compte.roles().contains(Role.ROLE_TS_USAGER)
                        && usager.toString().equals(compte.identifiantMetier()));
        if (dejaOuvert) {
            throw new CompteDUsagerDejaOuvert();
        }
    }

    private InvitationRemise emettre(ContexteAutorisation contexte, InvitationAuPortailDeLUsager.Destination destination,
                                     Instant maintenant) {
        InvitationEmise emise = InvitationAuPortailDeLUsager.emettre(destination, new InvitationAuPortailDeLUsager.Emission(
                contexte.identifiantUtilisateur(), maintenant, regles.durees().retenue(contexte.etablissement())),
                regles.alea());
        sources.invitations().enregistrer(emise.invitation());
        return new InvitationRemise(VueInvitation.de(emise.invitation(), maintenant), emise.code().valeur(),
                ADRESSE_D_ACTIVATION + emise.jeton().valeur());
    }
}
