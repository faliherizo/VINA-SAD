package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.consentement.PorteeConsentement;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.CoordonneesDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.InvitationEmise;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.ProcheInvite;
import ca.vinaitsolution.telesoin.domain.usager.RemiseDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * « Inviter au portail » (US-642, ADR-0244) : le geste du personnel qui émet l'invitation à usage unique de l'usager,
 * ou celle d'un nouveau proche aidant qu'il désigne. Aucun compte ne s'ouvre ici — il s'ouvrira à l'activation
 * (US-643) —, et le jeton comme le code ne sont rendus qu'une fois, à qui fait le geste.
 *
 * <p>L'usager : sa fiche, la finalité « portail » accordée, aucun compte actif ni aucune invitation active. Un proche :
 * sa fiche, la permission des consentements en plus — le consentement de l'usager naîtra de l'activation, avec la
 * portée choisie ici —, et autant de proches que l'usager en désigne (décision du 2026-12-12).
 *
 * <p>La remise (US-644) : le lien et le code partent par deux canaux distincts dès que le lien voyage à distance, aux
 * seules coordonnées de la fiche; un proche reçoit la sienne en main propre. Le journal retient les canaux, jamais
 * les secrets.
 *
 * <p>La réémission (US-645) : le lien échu, le code perdu, le mot de passe oublié. L'invitation active de l'usager est
 * révoquée, une nouvelle part; si l'usager a déjà un compte, son activation en remplacera le mot de passe, sans en
 * ouvrir un second ni toucher au second facteur. Un compte suspendu ne se rouvre pas ainsi.
 */
public class InviterAuPortail {

    /** L'adresse de la page d'activation; le jeton passe dans le fragment, que ni serveur ni journal ne reçoit. */
    public static final String ADRESSE_D_ACTIVATION = AdresseDActivation.CHEMIN;

    private final Sources sources;
    private final Regles regles;
    private final RemettreLInvitation remettre;

    /** Ce que l'invitation lit et écrit. */
    public record Sources(DepotInvitationsAuPortailDeLUsager invitations, DepotUsagers usagers, DepotComptes comptes,
                          ConsulterLesReferentiels referentiels) {
    }

    /**
     * Ce qui la décide : le consentement « portail », la durée de l'établissement, l'aléa, l'horloge; et la situation
     * de l'usager — inaptitude, seuil d'âge (US-646) —, qui ferme son invitation à lui.
     */
    public record Regles(ConsentementAuPortail consentement, DureesDesInvitations durees, AleaDesInvitations alea,
                         Clock horloge, SituationsDesUsagers situations) {
    }

    /** Le nouveau proche aidant et la portée du consentement que l'usager lui accorde. */
    public record CommandeProche(String nom, boolean consultation, boolean saisie, boolean notifications) {
    }

    /**
     * L'invitation émise et ce que le personnel en remet lui-même, montré une seule fois : le code, sauf s'il est
     * parti par texto; le lien relatif, sauf s'il est parti à distance.
     *
     * @param codeDeRemise    nul si le code est parti par texto
     * @param lienDActivation nul si le lien est parti par courriel ou texto
     */
    public record InvitationRemise(VueInvitation invitation, String codeDeRemise, String lienDActivation,
                                   RemiseDeLInvitation remise) implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return remise.precisionAuJournal();
        }
    }

    public InviterAuPortail(Sources sources, Regles regles, RemettreLInvitation remettre) {
        this.sources = sources;
        this.regles = regles;
        this.remettre = remettre;
    }

    @Journalise(ActeJournalise.INVITER_AU_PORTAIL)
    public InvitationRemise inviterLUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                           CommandeDeRemise remise) {
        AccesAuPortail.exigerLaPermission(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        regles.situations().exigerQueLUsagerAgisseLuiMeme(contexte, fiche);
        regles.consentement().exigerAccorde(contexte.etablissement(), usager);
        AccesAuPortail.exigerAucunCompteSuspendu(sources.comptes(), contexte, usager);
        AccesAuPortail.exigerAucunCompte(sources.comptes(), contexte, usager);
        Instant maintenant = regles.horloge().instant();
        InvitationAuPortailDeLUsager.exigerAucuneInvitationActiveDeLUsager(sources.invitations().deLaFiche(contexte, usager),
                maintenant);
        return emettre(contexte, new InvitationAuPortailDeLUsager.Destination(usager, contexte.etablissement(),
                Optional.empty()), new Remise(remise, CoordonneesDeRemise.deLaFiche(fiche)), maintenant, () -> { });
    }

    /**
     * Réémet l'invitation de l'usager (US-645) : la nouvelle part d'abord; la précédente, encore active, n'est révoquée
     * qu'une fois la remise faite, pour qu'un envoi en échec ne laisse l'usager sans aucun lien valable.
     */
    @Journalise(ActeJournalise.REEMETTRE_L_INVITATION)
    public InvitationRemise reemettreALUsager(ContexteAutorisation contexte, IdentifiantUsager usager,
                                              CommandeDeRemise remise) {
        AccesAuPortail.exigerLaPermission(contexte);
        Usager fiche = AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        regles.situations().exigerQueLUsagerAgisseLuiMeme(contexte, fiche);
        regles.consentement().exigerAccorde(contexte.etablissement(), usager);
        AccesAuPortail.exigerAucunCompteSuspendu(sources.comptes(), contexte, usager);
        Instant maintenant = regles.horloge().instant();
        List<InvitationAuPortailDeLUsager> actives = activesDeLUsager(
                sources.invitations().deLaFiche(contexte, usager), maintenant);
        return emettre(contexte, new InvitationAuPortailDeLUsager.Destination(usager, contexte.etablissement(),
                Optional.empty()), new Remise(remise, CoordonneesDeRemise.deLaFiche(fiche)), maintenant,
                () -> actives.forEach(precedente -> {
                    precedente.revoquer(contexte.identifiantUtilisateur(), maintenant);
                    sources.invitations().enregistrer(precedente);
                }));
    }

    /** Les invitations de l'usager lui-même encore actives : celles des proches ne sont pas réémises ici. */
    static List<InvitationAuPortailDeLUsager> activesDeLUsager(List<InvitationAuPortailDeLUsager> deLaFiche,
                                                              Instant maintenant) {
        return deLaFiche.stream().filter(invitation -> invitation.nature() == NatureDInvitation.USAGER
                && invitation.etatA(maintenant) == EtatDeLInvitation.ACTIVE).toList();
    }

    @Journalise(ActeJournalise.INVITER_AU_PORTAIL)
    public InvitationRemise inviterUnProche(ContexteAutorisation contexte, IdentifiantUsager usager,
                                            CommandeProche commande, CommandeDeRemise remise) {
        return inviterUnTiers(contexte, usager, commande.nom(),
                new PorteeConsentement(commande.consultation(), commande.saisie(), commande.notifications()), remise);
    }

    /**
     * Invite le représentant de l'usager (US-646) : un proche dont le consentement, à l'activation, aura la portée
     * « représentation ». Journalisé par {@link DesignerUnRepresentant}, qui seul l'appelle et tient la représentation.
     */
    public InvitationRemise inviterUnRepresentant(ContexteAutorisation contexte, IdentifiantUsager usager, String nom,
                                                  CommandeDeRemise remise) {
        return inviterUnTiers(contexte, usager, nom, PorteeConsentement.deRepresentation(), remise);
    }

    private InvitationRemise inviterUnTiers(ContexteAutorisation contexte, IdentifiantUsager usager, String nom,
                                            PorteeConsentement portee, CommandeDeRemise remise) {
        AccesAuPortail.exigerLesPermissionsDeLiaison(contexte);
        AccesAuPortail.exigerLaFiche(sources.usagers(), contexte, usager);
        ProcheInvite proche = new ProcheInvite(nom, portee,
                ProchesAidantsDuReferentiel.premierActif(sources.referentiels(), contexte.etablissement()));
        return emettre(contexte, new InvitationAuPortailDeLUsager.Destination(usager, contexte.etablissement(),
                Optional.of(proche)), new Remise(remise, CoordonneesDeRemise.duProche()), regles.horloge().instant(),
                () -> { });
    }

    /** La remise commandée et les coordonnées où elle peut partir. */
    private record Remise(CommandeDeRemise commande, CoordonneesDeRemise coordonnees) {
    }


    /**
     * Émet, remet, puis enregistre : un envoi qui échoue ne laisse aucune invitation active, qui bloquerait la
     * suivante sans que personne ait reçu de lien. Ce qui doit suivre la remise réussie — révoquer l'invitation
     * remplacée (US-645) — se fait juste avant l'enregistrement.
     */
    private InvitationRemise emettre(ContexteAutorisation contexte, InvitationAuPortailDeLUsager.Destination destination,
                                     Remise remise, Instant maintenant, Runnable apresLaRemise) {
        remettre.exigerPossible(remise.commande().remise(), remise.coordonnees());
        InvitationEmise emise = InvitationAuPortailDeLUsager.emettre(destination, new InvitationAuPortailDeLUsager.Emission(
                contexte.identifiantUtilisateur(), maintenant, regles.durees().retenue(contexte.etablissement())),
                regles.alea());
        RemettreLInvitation.PartsAMontrer parts = remettre.remettre(contexte.etablissement(), remise.commande(),
                remise.coordonnees(), emise);
        apresLaRemise.run();
        sources.invitations().enregistrer(emise.invitation());
        return new InvitationRemise(VueInvitation.de(emise.invitation(), maintenant), parts.code().orElse(null),
                parts.lien().orElse(null), remise.commande().remise());
    }
}
