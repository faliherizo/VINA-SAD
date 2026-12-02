package ca.vinaitsolution.telesoin.application.intervention;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Les brouillons que la personne connectée a laissés en cours, tous usagers confondus (US-573, maquette E01,
 * Q-E01-1; ADR-0181, note 6) : la carte « À terminer » de « Ma journée ».
 *
 * <p>Jusqu'ici, un brouillon ne se retrouvait qu'en rouvrant le dossier de son usager (critère 4.5, ADR-0057) :
 * celui commencé chez un usager qu'on ne revoit pas de la semaine restait oublié. Cette lecture ne donne que de
 * quoi le nommer et le rouvrir; il se reprend dans le dossier, sous les droits d'avant.
 *
 * <p>Chaque nature suit sa permission : les notes celle de la consignation, les formulaires celle de leur
 * saisie. Qui n'a que l'une voit ses brouillons de cette nature; qui n'a aucune des deux est refusé. La portée
 * d'équipe de chaque permission s'applique dans la requête : un brouillon d'un usager qu'on ne voit plus
 * n'apparaît pas.
 */
public class LireMesBrouillons {

    static final String CONSIGNER = "dossier-sante.dossier.consigner";
    static final String REMPLIR = "questionnaires.formulaires.remplir";
    /** Une carte d'accueil, non une archive : au-delà, la personne a d'abord des brouillons à trier. */
    static final int BROUILLONS_LUS = 50;

    private final LectureDesBrouillonsATerminer lecture;
    private final PorteeDuDossier portee;

    public LireMesBrouillons(LectureDesBrouillonsATerminer lecture, PorteeDuDossier portee) {
        this.lecture = lecture;
        this.portee = portee;
    }

    /** Les brouillons en cours de la personne, les plus récemment enregistrés d'abord. */
    @Journalise(ActeJournalise.CONSULTER_MES_BROUILLONS)
    public List<BrouillonATerminer> lire(ContexteAutorisation contexte) {
        boolean notes = contexte.possedePermission(CONSIGNER, Role.ROLE_TS_INTERVENANT);
        boolean formulaires = contexte.possedePermission(REMPLIR, Role.ROLE_TS_INTERVENANT);
        if (!notes && !formulaires) {
            throw new AccesRefuse("refus.application.intervention.aucun-brouillon-permis",
                    "Vos brouillons ne vous sont pas ouverts : il faut la permission de consigner une note "
                            + "({{consigner}}) ou de remplir un formulaire ({{remplir}}).",
                    ParametreDeRefus.texte("consigner", CONSIGNER), ParametreDeRefus.texte("remplir", REMPLIR));
        }
        List<BrouillonATerminer> lus = new ArrayList<>();
        if (notes) {
            lus.addAll(lecture.notesEnCours(contexte, portee.de(contexte, CONSIGNER), BROUILLONS_LUS));
        }
        if (formulaires) {
            lus.addAll(lecture.formulairesEnCours(contexte, portee.de(contexte, REMPLIR), BROUILLONS_LUS));
        }
        return lus.stream()
                .sorted(Comparator.comparing(BrouillonATerminer::modifieA).reversed()
                        .thenComparing(brouillon -> brouillon.identifiant().toString()))
                .limit(BROUILLONS_LUS)
                .toList();
    }
}
