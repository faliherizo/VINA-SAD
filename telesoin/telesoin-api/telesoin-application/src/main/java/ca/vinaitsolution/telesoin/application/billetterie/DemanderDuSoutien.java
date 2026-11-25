package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.SaisieDeLaDemande;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.List;
import java.util.UUID;

/**
 * Devis 14.1 et 14.2 (ADR-0105) — une personne de l'établissement consigne une demande de soutien, reçoit son numéro
 * de référence et en suit l'état jusqu'à la fermeture : elle commente, rouvre une demande résolue qui ne l'est pas
 * vraiment, ou la ferme en donnant son accord.
 *
 * <p>Chacun voit ses propres demandes; qui porte {@value #SUIVRE} voit toutes celles de son établissement. Une demande
 * d'ailleurs, ou d'un autre demandeur sans cette permission, est introuvable d'ici. Les notes internes du soutien ne
 * sont jamais rendues.
 */
public class DemanderDuSoutien {

    static final String DEMANDER = "plateforme.billetterie.demander";
    static final String SUIVRE = "plateforme.billetterie.suivre";

    private final PortesDeLaBilletterie portes;

    public DemanderDuSoutien(PortesDeLaBilletterie portes) {
        this.portes = portes;
    }

    @Journalise(ActeJournalise.OUVRIR_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet ouvrir(ContexteAutorisation contexte, SaisieDeLaDemande saisie) {
        exigerDeDemander(contexte);
        BilletDeSoutien billet = BilletDeSoutien.ouvrir(portes.ouverture(contexte.identifiantUtilisateur()),
                contexte.etablissement(), saisie);
        portes.billetterie().ouvrir(billet);
        return vue(billet);
    }

    /** Les demandes de l'appelant, ou de tout l'établissement pour qui les suit. */
    @Journalise(ActeJournalise.CONSULTER_LES_DEMANDES_DE_SOUTIEN)
    public List<VueDuBillet> lister(ContexteAutorisation contexte) {
        exigerDeDemander(contexte);
        return portes.suivi().de(contexte.etablissement()).stream().filter(billet -> visible(contexte, billet))
                .map(this::vue).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_DEMANDES_DE_SOUTIEN)
    public VueDuBillet consulter(ContexteAutorisation contexte, UUID identifiant) {
        return vue(sienne(contexte, identifiant));
    }

    @Journalise(ActeJournalise.SUIVRE_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet commenter(ContexteAutorisation contexte, UUID identifiant, String texte) {
        BilletDeSoutien billet = sienne(contexte, identifiant);
        return portes.consigner(billet.commenter(portes.geste(contexte.identifiantUtilisateur()), texte, false),
                false);
    }

    @Journalise(ActeJournalise.SUIVRE_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet rouvrir(ContexteAutorisation contexte, UUID identifiant, String motif) {
        BilletDeSoutien billet = sienne(contexte, identifiant);
        return portes.consigner(billet.rouvrir(portes.geste(contexte.identifiantUtilisateur()), motif,
                portes.regles().delaiDeReouverture()), false);
    }

    /** L'accord du demandeur à la fermeture d'une demande résolue (processus de soutien, 12 § 1, étape 5). */
    @Journalise(ActeJournalise.SUIVRE_UNE_DEMANDE_DE_SOUTIEN)
    public VueDuBillet fermer(ContexteAutorisation contexte, UUID identifiant) {
        BilletDeSoutien billet = sienne(contexte, identifiant);
        return portes.consigner(billet.fermer(portes.geste(contexte.identifiantUtilisateur())), false);
    }

    private static void exigerDeDemander(ContexteAutorisation contexte) {
        contexte.exigerPermission(DEMANDER, Role.ROLE_TS_ADMINISTRATION, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_INTERVENANT);
    }

    private BilletDeSoutien sienne(ContexteAutorisation contexte, UUID identifiant) {
        exigerDeDemander(contexte);
        return portes.billetterie().billet(identifiant).filter(billet -> visible(contexte, billet))
                .orElseThrow(() -> PortesDeLaBilletterie.introuvable(identifiant));
    }

    private static boolean visible(ContexteAutorisation contexte, BilletDeSoutien billet) {
        return billet.etablissement().filter(contexte.etablissement()::equals).isPresent()
                && (billet.demandeur().equals(contexte.identifiantUtilisateur())
                || contexte.possedePermission(SUIVRE, Role.ROLE_TS_ADMINISTRATION));
    }

    private VueDuBillet vue(BilletDeSoutien billet) {
        return VueDuBillet.de(billet, portes.regles(), portes.maintenant(), false);
    }
}
