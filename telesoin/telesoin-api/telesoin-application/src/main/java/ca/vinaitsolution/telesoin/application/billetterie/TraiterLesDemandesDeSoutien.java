package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.UUID;
import java.util.function.BiFunction;

/**
 * Devis 14.2 et Contrat 10.19 (ADR-0105) — le service de soutien de la plateforme tient la file des demandes de tous
 * les établissements et de la supervision : il attribue la priorité (10.19.01), prend en charge (« retour d'appel »,
 * 10.19.04), commente — publiquement ou en note interne —, résout (10.19.05) et ferme.
 *
 * <p>Réservé au soutien de la plateforme ({@code plateforme.billetterie.traiter}, réservée à l'exploitation comme les
 * autres fonctions de la plateforme) : le super-administrateur n'a pas de permission d'établissement, la vérification
 * reste par rôle codé.
 */
public class TraiterLesDemandesDeSoutien {

    private final PortesDeLaBilletterie portes;

    public TraiterLesDemandesDeSoutien(PortesDeLaBilletterie portes) {
        this.portes = portes;
    }

    /** Les demandes non fermées, de la plus récente à la plus ancienne, avec leurs échéances. */
    @Journalise(ActeJournalise.CONSULTER_LA_BILLETTERIE_DU_SOUTIEN)
    public List<VueDuBillet> file(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return portes.suivi().nonFermees().stream().map(this::vue).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LA_BILLETTERIE_DU_SOUTIEN)
    public VueDuBillet consulter(ContexteAutorisation contexte, UUID identifiant) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return vue(portes.billet(identifiant));
    }

    @Journalise(ActeJournalise.TRAITER_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet qualifier(ContexteAutorisation contexte, UUID identifiant, PrioriteDeSoutien priorite) {
        return geste(contexte, identifiant, (billet, par) -> billet.qualifier(portes.geste(par), priorite));
    }

    @Journalise(ActeJournalise.TRAITER_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet prendreEnCharge(ContexteAutorisation contexte, UUID identifiant) {
        return geste(contexte, identifiant, (billet, par) -> billet.prendreEnCharge(portes.geste(par)));
    }

    /** Un commentaire public, que le demandeur lit, ou une note interne, qu'il ne lit pas. */
    @Journalise(ActeJournalise.TRAITER_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet commenter(ContexteAutorisation contexte, UUID identifiant, Commentaire commentaire) {
        return geste(contexte, identifiant, (billet, par) -> billet.commenter(portes.geste(par), commentaire.texte(),
                commentaire.interne()));
    }

    @Journalise(ActeJournalise.TRAITER_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet resoudre(ContexteAutorisation contexte, UUID identifiant, String solution) {
        return geste(contexte, identifiant, (billet, par) -> billet.resoudre(portes.geste(par), solution));
    }

    @Journalise(ActeJournalise.TRAITER_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet fermer(ContexteAutorisation contexte, UUID identifiant) {
        return geste(contexte, identifiant, (billet, par) -> billet.fermer(portes.geste(par)));
    }

    /** Ce que le soutien écrit sur une demande. */
    public record Commentaire(String texte, boolean interne) {
    }

    private VueDuBillet geste(ContexteAutorisation contexte, UUID identifiant,
                              BiFunction<BilletDeSoutien, String, BilletDeSoutien> geste) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return portes.consigner(geste.apply(portes.billet(identifiant), contexte.identifiantUtilisateur()), true);
    }

    private VueDuBillet vue(BilletDeSoutien billet) {
        return VueDuBillet.de(billet, portes.regles(), portes.maintenant(), true);
    }
}
