package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.identite.CompteUtilisateur;
import ca.vinaitsolution.telesoin.domain.identite.DepotComptes;
import ca.vinaitsolution.telesoin.domain.identite.DepotSuspensionsDeComptes;
import ca.vinaitsolution.telesoin.domain.identite.MotifDeSuspension;
import ca.vinaitsolution.telesoin.domain.identite.SuspensionDeCompte;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotInvitationsAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.EtatDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.InvitationAuPortailDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.NatureDInvitation;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Suspendre le compte de l'usager pour un motif typé, et lever cette suspension (US-645, ADR-0244) : à la fin du suivi,
 * après le délai retenu; au décès, sans délai. Toute invitation encore active de la fiche — la sienne comme celles de
 * ses proches — est révoquée avec la suspension : un lien en circulation rouvrirait ce qui vient d'être fermé. À
 * l'inaptitude (US-646), seules les invitations de l'usager le sont : son représentant reçoit la sienne.
 *
 * <p>Une suspension se lève par sa cause seule, et le compte ne se réactive que si aucune autre suspension ne le tient
 * encore : une réinscription au suivi ne rouvre pas le compte d'un usager décédé. Les gestes viennent du système
 * (l'ordonnanceur, l'interface ADT), sous le contexte de l'établissement; ils sont journalisés avec leur motif.
 */
public class SuspendreLeCompteDeLUsager {

    /** L'auteur des révocations causées par une suspension. */
    static final String REVOQUEE_PAR_LA_SUSPENSION = "suspension du compte de l'usager";

    private final Sources sources;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /** Ce que la suspension lit et écrit. */
    public record Sources(DepotComptes comptes, DepotSuspensionsDeComptes suspensions,
                         DepotInvitationsAuPortailDeLUsager invitations) {
    }

    /** Ce qu'un geste a fait, pour le journal : le motif, le compte touché ou non, les invitations révoquées. */
    public record Effet(MotifDeSuspension motif, boolean compteTouche, int invitationsRevoquees)
            implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return "motif : " + motif.name() + (compteTouche ? "" : ", aucun compte touché")
                    + (invitationsRevoquees == 0 ? "" : ", invitations révoquées : " + invitationsRevoquees);
        }
    }

    public SuspendreLeCompteDeLUsager(Sources sources, Clock horloge, Supplier<UUID> identifiants) {
        this.sources = sources;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /**
     * Suspend le compte de la fiche pour ce motif et cette cause, et révoque ses invitations actives. Un compte déjà
     * suspendu pour la même cause n'en reçoit pas une seconde; un compte déjà désactivé reçoit quand même la suspension,
     * pour qu'elle le tienne fermé quand une autre se lèvera.
     */
    @Journalise(ActeJournalise.SUSPENDRE_LE_COMPTE_DE_L_USAGER)
    public Effet suspendre(ContexteAutorisation contexte, IdentifiantUsager usager, MotifDeSuspension motif,
                           UUID cause) {
        Instant maintenant = horloge.instant();
        int revoquees = revoquerLesInvitations(contexte, usager, motif, maintenant);
        Optional<CompteUtilisateur> compte = AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte, usager)
                .filter(trouve -> sources.suspensions().enVigueurDuCompte(contexte, trouve.identifiant()).stream()
                        .noneMatch(suspension -> suspension.cause().equals(cause)));
        compte.ifPresent(trouve -> {
            trouve.desactiver();
            sources.comptes().enregistrer(trouve);
            sources.suspensions().enregistrer(SuspensionDeCompte.commencer(identifiants.get(), trouve, motif, cause,
                    maintenant));
        });
        return new Effet(motif, compte.isPresent(), revoquees);
    }

    /**
     * Lève les suspensions de ce motif — de cette cause seule, si elle est donnée — et réactive le compte si plus rien
     * ne le tient suspendu.
     */
    @Journalise(ActeJournalise.REACTIVER_LE_COMPTE_DE_L_USAGER)
    public Effet lever(ContexteAutorisation contexte, IdentifiantUsager usager, MotifDeSuspension motif,
                       Optional<UUID> cause) {
        Optional<CompteUtilisateur> compte = AccesAuPortail.compteDeLaFiche(sources.comptes(), contexte, usager);
        if (compte.isEmpty()) {
            return new Effet(motif, false, 0);
        }
        Instant maintenant = horloge.instant();
        List<SuspensionDeCompte> enVigueur = sources.suspensions().enVigueurDuCompte(contexte,
                compte.get().identifiant());
        List<SuspensionDeCompte> levees = enVigueur.stream().filter(suspension -> suspension.motif() == motif
                && cause.map(suspension.cause()::equals).orElse(true)).toList();
        levees.forEach(suspension -> sources.suspensions().enregistrer(suspension.lever(maintenant)));
        boolean reactive = !levees.isEmpty() && levees.size() == enVigueur.size() && !compte.get().estActif();
        if (reactive) {
            compte.get().reactiver();
            sources.comptes().enregistrer(compte.get());
        }
        return new Effet(motif, reactive, 0);
    }

    /** Les invitations actives de la fiche; celles des proches, seulement si le motif ferme tout l'accès (US-646). */
    private int revoquerLesInvitations(ContexteAutorisation contexte, IdentifiantUsager usager,
                                       MotifDeSuspension motif, Instant maintenant) {
        List<InvitationAuPortailDeLUsager> actives = sources.invitations().deLaFiche(contexte, usager).stream()
                .filter(invitation -> invitation.etatA(maintenant) == EtatDeLInvitation.ACTIVE)
                .filter(invitation -> motif.revoqueLesInvitationsDesProches()
                        || invitation.nature() == NatureDInvitation.USAGER)
                .toList();
        actives.forEach(invitation -> {
            invitation.revoquer(REVOQUEE_PAR_LA_SUSPENSION, maintenant);
            sources.invitations().enregistrer(invitation);
        });
        return actives.size();
    }
}
