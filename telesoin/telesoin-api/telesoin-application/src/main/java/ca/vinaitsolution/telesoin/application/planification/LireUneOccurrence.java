package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueDeplacementConsigne;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.organisation.Equipe;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.planification.OccurrenceDIntervention;
import java.util.List;

/**
 * Une occurrence de l'agenda lue par son identifiant (US-575, maquette E09, Q-E01-2; ADR-0181, note 8) : ce qu'il
 * faut à l'agenda pour s'ouvrir sur elle depuis une adresse — « Régler » une anomalie de l'accueil, un lien gardé —
 * sans savoir d'avance son jour ni son équipe. La vue est celle de l'agenda, au fuseau de l'établissement.
 *
 * <p>Elle se lit sous les mêmes droits que l'agenda qui la montrerait : la personne qui y participe la lit par son
 * propre agenda; les autres, par la vue d'équipe, dans sa portée — l'occurrence relève d'une de ses équipes, ou l'un
 * de ses participants en est membre, comme dans l'agenda d'une équipe. Hors de ces droits, ou d'un autre
 * établissement, elle est introuvable plutôt que refusée : son existence ne se devine pas.
 */
public class LireUneOccurrence {

    private final AccesALaPlanification acces;

    public LireUneOccurrence(SourcesDeLaPlanification sources) {
        this.acces = new AccesALaPlanification(sources);
    }

    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public VueOccurrence lire(ContexteAutorisation contexte, String identifiant) {
        List<OccurrenceDIntervention> une = List.of(visibleOuIntrouvable(contexte, identifiant));
        return LectureDeLAgenda.pour(acces, contexte, une).vues(une).getFirst();
    }

    /**
     * Les déplacements consignés de l'occurrence, du plus ancien au plus récent (critères 5.3 et 5.5, ADR-0184) :
     * périodes, auteur, instant, motif et conflits acceptés ou levés par dérogation. Mêmes droits que l'occurrence.
     */
    @Journalise(ActeJournalise.CONSULTER_L_AGENDA)
    public List<VueDeplacementConsigne> deplacements(ContexteAutorisation contexte, String identifiant) {
        OccurrenceDIntervention trouvee = visibleOuIntrouvable(contexte, identifiant);
        LectureDeLAgenda lecture = LectureDeLAgenda.pour(acces, contexte, List.of(trouvee));
        return acces.sources().interventions().deplacementsDe(contexte, trouvee.identifiant()).stream()
                .map(lecture::vueDeplacement).toList();
    }

    private OccurrenceDIntervention visibleOuIntrouvable(ContexteAutorisation contexte, String identifiant) {
        AccesALaPlanification.exigerSonAgenda(contexte);
        return acces.sources().interventions()
                .occurrence(contexte, AccesALaPlanification.cle(identifiant, "Occurrence"))
                .filter(occurrence -> visible(contexte, occurrence))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.planification.occurrence-introuvable",
                        "Occurrence introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
    }

    private boolean visible(ContexteAutorisation contexte, OccurrenceDIntervention occurrence) {
        if (occurrence.intervenants().contains(contexte.identifiantUtilisateur())) {
            return true;
        }
        if (!contexte.possedePermission("planification.equipe.consulter", Role.ROLE_TS_PILOTAGE)) {
            return false;
        }
        if (!contexte.estLimiteeALEquipe(AccesALaPlanification.EQUIPE)) {
            return true;
        }
        return acces.sources().organisation().equipesDe(contexte, contexte.identifiantUtilisateur()).stream()
                .filter(Equipe::estActive)
                .anyMatch(equipe -> equipe.identifiant().equals(occurrence.equipe())
                        || occurrence.intervenants().stream().anyMatch(equipe::compte));
    }
}
