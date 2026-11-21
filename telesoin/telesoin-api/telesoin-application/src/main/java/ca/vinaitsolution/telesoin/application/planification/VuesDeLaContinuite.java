package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueChoix;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueConflit;
import ca.vinaitsolution.telesoin.application.planification.VuesDeLaPlanification.VueOccurrence;
import java.util.List;

/**
 * Ce que montrent les gestes de continuité (critères 2.7, 5.5, 5.11 et 5.12, ADR-0044), dates et heures
 * déjà dites au fuseau de l'établissement, états en toutes lettres.
 */
public final class VuesDeLaContinuite {

    private VuesDeLaContinuite() {
    }

    /**
     * Une occurrence à venir d'un intervenant, et s'il est indisponible à ce moment — absence, horaire,
     * pause (lot E1) : celles qu'il faut confier à quelqu'un d'autre.
     */
    public record VueOccurrenceARemplacer(VueOccurrence occurrence, boolean indisponible) {
    }

    /**
     * Un remplaçant possible, et ce que les contrôles de l'assignation (critère 5.3) relèvent pour lui. Un
     * conflit bloquant le rend non proposable; la décision reste humaine.
     */
    public record VueRemplacant(String intervenant, boolean proposable, List<VueConflit> conflits) {
    }

    /** Une reprise : le jour, la note, qui et quand. */
    public record VueReprise(String le, String note, String par, String enregistreeA) {
    }

    /**
     * Une suspension des services d'un usager, avec les occurrences qu'elle a tenues en attente.
     *
     * @param au              dernier jour suspendu, ou {@code null} jusqu'à la reprise
     * @param services        services visés; vide pour tous
     * @param occurrences     les occurrences touchées, telles qu'elles sont aujourd'hui
     */
    public record VueSuspension(String identifiant, String usager, VueChoix motif, String precision, String du,
                                String au, List<VueChoix> services, String par, String le, boolean enCours,
                                VueReprise reprise, int nombreSuspendues, int nombreReprises,
                                List<VueOccurrence> occurrences) {
    }

    /**
     * Un élément de la charge, dans l'aperçu ou le rapport d'un transfert.
     *
     * @param empechement pourquoi il reste en place, ou {@code null} s'il passe
     * @param avertissements les avertissements que lève l'intervenant qui reçoit, à accepter avec un motif
     */
    public record VueElement(String nature, String libelleNature, String identifiant, String usager,
                             String libelle, boolean transferable, String empechement,
                             List<VueConflit> avertissements) {
    }

    /**
     * L'aperçu d'un transfert, avant exécution : rien n'est écrit.
     *
     * @param naturesNonOffertes ce que le transfert ne peut pas déplacer pour la personne — module inactif
     *                           ou droit absent —, dit pour que rien ne paraisse oublié
     */
    public record VueApercu(String sortant, String entrant, String usager, String dateDEffet, boolean enBloc,
                            List<VueElement> elements, long transferables, long laissesEnPlace,
                            long avertissements, List<String> naturesNonOffertes) {
    }

    /** Un transfert exécuté, et son rapport. */
    public record VueTransfert(String identifiant, String sortant, String entrant, String usager, String dateDEffet,
                               boolean enBloc, VueChoix motif, String precision, String motifDAcceptation,
                               String par, String le, long transferes, long laissesEnPlace,
                               List<VueElement> elements) {
    }
}
