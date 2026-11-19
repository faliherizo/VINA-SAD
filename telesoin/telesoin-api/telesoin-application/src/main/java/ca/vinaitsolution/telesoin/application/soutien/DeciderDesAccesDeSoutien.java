package ca.vinaitsolution.telesoin.application.soutien;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.soutien.AccesDeSoutien;
import ca.vinaitsolution.telesoin.domain.soutien.SituationDeLAcces;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.function.UnaryOperator;

/**
 * Devis 16.7 (ADR-0037) — l'établissement voit les accès de soutien qui le visent, en décide et voit ce
 * qui a été fait sous eux.
 *
 * <p>Il approuve (pour la durée demandée ou moins), refuse ou révoque; toujours pour son propre
 * établissement — l'accès d'un autre est introuvable d'ici. Le demandeur, qui n'appartient pas à
 * l'établissement, ne pourrait de toute façon pas décider : le domaine le refuse aussi.
 */
public class DeciderDesAccesDeSoutien {

    static final String CONSULTER = "plateforme.soutien.consulter";
    static final String DECIDER = "plateforme.soutien.decider";

    private final PortesDuSoutien portes;

    public DeciderDesAccesDeSoutien(PortesDuSoutien portes) {
        this.portes = portes;
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ACCES_DE_SOUTIEN)
    public List<VueAccesDeSoutien> lister(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        return portes.acces().de(contexte.etablissement()).stream().map(portes::vue).toList();
    }

    /**
     * Les accès en cours, pour la bannière que voit l'administration de l'établissement.
     *
     * <p>Non journalisé : la bannière se lit à chaque ouverture de page; elle ne rend ni motif ni acte,
     * seulement le fait qu'un accès est ouvert et son échéance. La liste complète, elle, l'est.
     */
    public List<VueAccesDeSoutien> enCours(ContexteAutorisation contexte) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        Instant maintenant = portes.horodatage().maintenant();
        return portes.acces().de(contexte.etablissement()).stream()
                .filter(acces -> acces.situationLe(maintenant) == SituationDeLAcces.EN_COURS)
                .map(portes::vue).toList();
    }

    @Journalise(ActeJournalise.CONSULTER_LES_ACCES_DE_SOUTIEN)
    public List<VueAccesDeSoutien.VueActe> actes(ContexteAutorisation contexte, UUID acces) {
        contexte.exigerPermission(CONSULTER, Role.ROLE_TS_ADMINISTRATION);
        portes.accesDe(contexte.etablissement(), acces);
        return portes.actes().de(contexte.etablissement(), acces).stream().map(VueAccesDeSoutien.VueActe::de)
                .toList();
    }

    /** @param heures {@code null} : la durée demandée */
    @Journalise(ActeJournalise.APPROUVER_UN_ACCES_DE_SOUTIEN)
    public VueAccesDeSoutien approuver(ContexteAutorisation contexte, UUID acces, Integer heures) {
        return decider(contexte, acces, demande -> demande.approuver(contexte.identifiantUtilisateur(), heures,
                portes.horodatage().maintenant()));
    }

    @Journalise(ActeJournalise.REFUSER_UN_ACCES_DE_SOUTIEN)
    public VueAccesDeSoutien refuser(ContexteAutorisation contexte, UUID acces, String motif) {
        return decider(contexte, acces, demande -> demande.refuser(contexte.identifiantUtilisateur(), motif,
                portes.horodatage().maintenant()));
    }

    @Journalise(ActeJournalise.REVOQUER_UN_ACCES_DE_SOUTIEN)
    public VueAccesDeSoutien revoquer(ContexteAutorisation contexte, UUID acces, String motif) {
        return decider(contexte, acces, enCours -> enCours.revoquer(contexte.identifiantUtilisateur(), motif,
                portes.horodatage().maintenant()));
    }

    private VueAccesDeSoutien decider(ContexteAutorisation contexte, UUID identifiant,
                                      UnaryOperator<AccesDeSoutien> decision) {
        contexte.exigerPermission(DECIDER, Role.ROLE_TS_ADMINISTRATION);
        AccesDeSoutien decide = decision.apply(portes.accesDe(contexte.etablissement(), identifiant));
        portes.acces().decider(decide);
        return portes.vue(decide);
    }
}
