package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.DemandeDeSoutien;
import java.util.List;

/**
 * Devis 16.7 (ADR-0037) — le soutien de la plateforme demande un accès à un établissement : motif,
 * billet, portée et durée bornée par le plafond de l'établissement. La demande n'ouvre rien; elle est
 * versée au journal de l'établissement visé, qui la voit avant d'en décider.
 *
 * <p>Le soutien est l'exploitation de la plateforme ({@link Role#ROLE_TS_SUPER_ADMIN}) : aucun autre rôle
 * ne traverse les établissements.
 */
public class DemanderUnAccesDeSoutien {

    private final PortesDuSoutien portes;

    public DemanderUnAccesDeSoutien(PortesDuSoutien portes) {
        this.portes = portes;
    }

    @Journalise(ActeJournalise.DEMANDER_UN_ACCES_DE_SOUTIEN)
    public VueAccesDeSoutien demander(ContexteAutorisation contexte, @EtablissementVise String code,
                                      DemandeDeSoutien demande) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = portes.etablissementInscrit(code);
        AccesDeSoutien acces = AccesDeSoutien.demander(portes.horodatage().nouvelIdentifiant(), etablissement,
                contexte.identifiantUtilisateur(), demande, portes.plafondEnHeures(etablissement),
                portes.horodatage().maintenant());
        portes.acces().demander(acces);
        return portes.vue(acces);
    }

    /** Les accès demandés par le soutien de la plateforme, tous établissements, avec leur situation. */
    @Journalise(ActeJournalise.CONSULTER_LES_ACCES_DE_SOUTIEN)
    public List<VueAccesDeSoutien> lister(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return portes.acces().tous().stream().map(portes::vue).toList();
    }
}
