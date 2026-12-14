package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.usager.AleaDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.CompteDUsagerSuspendu;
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
 *
 * <p>Le « mot de passe oublié » (US-645) passe par la même demande, pour que la réponse publique reste la même : si la
 * fiche a déjà un compte actif, l'acceptation <em>réémet</em> le lien — l'invitation active est révoquée, le nouveau
 * lien part au courriel de la fiche, et son activation remplacera le mot de passe sans toucher au second facteur.
 * L'accord, déjà donné, ne se consigne pas une seconde fois. Par la concordance automatique, ce n'est admis que si
 * l'établissement a ouvert la réémission en libre-service ({@link ReemissionEnLibreService}, désactivée par défaut);
 * sinon la demande attend une intervenante. Un compte suspendu ne se réémet jamais.
 */
public class AccorderLAccesDeLaDemande {

    private final Sources sources;
    private final Regles regles;
    private final RemettreLInvitation remettre;

    /** Ce que l'acceptation lit et écrit. */
    public record Sources(DepotDemandesDAcces demandes, DepotInvitationsAuPortailDeLUsager invitations,
                          DepotComptes comptes) {
    }

    /**
     * Ce qui la décide : l'accord à consigner, le consentement à relire, la durée, l'aléa et l'horloge; et la situation
     * de l'usager (US-646) — un usager inapte ou sous le seuil d'âge n'a pas son propre compte.
     */
    public record Regles(AccordDeLaDemande accord, ConsentementAuPortail consentement, DureesDesInvitations durees,
                         AleaDesInvitations alea, ReemissionEnLibreService libreService, Clock horloge,
                         SituationsDesUsagers situations) {
    }

    public AccorderLAccesDeLaDemande(Sources sources, Regles regles, RemettreLInvitation remettre) {
        this.sources = sources;
        this.regles = regles;
        this.remettre = remettre;
    }

    /**
     * Accepte la demande par la concordance automatique : comme {@link #accorder}, sauf qu'une réémission n'y est admise
     * que si l'établissement l'a ouverte en libre-service (US-645).
     */
    public VueInvitation accorderParConcordance(ContexteAutorisation contexte, Usager fiche,
                                                DemandeDAccesAuPortail demande) {
        boolean compteOuvert = AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte, fiche.identifiant())
                .isPresent();
        if (compteOuvert && !regles.libreService().permise(contexte.etablissement())) {
            throw new ReemissionEnLibreServiceDesactivee();
        }
        return accorder(contexte, fiche, demande);
    }

    /** Accepte la demande pour cette fiche : accord, invitation envoyée, demande acceptée; ou réémission (US-645). */
    public VueInvitation accorder(ContexteAutorisation contexte, Usager fiche, DemandeDAccesAuPortail demande) {
        regles.situations().exigerQueLUsagerAgisseLuiMeme(contexte, fiche);
        Instant maintenant = regles.horloge().instant();
        Optional<CompteUtilisateur> compte = AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte,
                fiche.identifiant());
        if (compte.isPresent()) {
            return reemettre(contexte, fiche, demande, compte.get(), maintenant);
        }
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

    /** Le compte existe : nouveau lien, l'invitation active révoquée une fois la remise faite, demande acceptée. */
    private VueInvitation reemettre(ContexteAutorisation contexte, Usager fiche, DemandeDAccesAuPortail demande,
                                    CompteUtilisateur compte, Instant maintenant) {
        if (!demande.estEnAttenteA(maintenant)) {
            throw new DemandeDAccesDejaTraitee();
        }
        if (!compte.estActif()) {
            throw new CompteDUsagerSuspendu();
        }
        regles.consentement().exigerAccorde(contexte.etablissement(), fiche.identifiant());
        remettre.exigerLeLienDeLaDemandePossible(CoordonneesDeRemise.deLaFiche(fiche));
        InvitationEmise emise = emettre(contexte, fiche, maintenant);
        remettre.remettreLeLienDeLaDemande(contexte.etablissement(), demande.saisie().langue(),
                CoordonneesDeRemise.deLaFiche(fiche), emise);
        revoquerLesPrecedentes(contexte, fiche, maintenant);
        sources.invitations().enregistrer(emise.invitation());
        demande.accepter(fiche.identifiant(), contexte.identifiantUtilisateur(), maintenant);
        sources.demandes().enregistrer(demande);
        return VueInvitation.de(emise.invitation(), maintenant);
    }

    private void revoquerLesPrecedentes(ContexteAutorisation contexte, Usager fiche, Instant maintenant) {
        InviterAuPortail.activesDeLUsager(sources.invitations().deLaFiche(contexte, fiche.identifiant()), maintenant)
                .forEach(precedente -> {
                    precedente.revoquer(contexte.identifiantUtilisateur(), maintenant);
                    sources.invitations().enregistrer(precedente);
                });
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
