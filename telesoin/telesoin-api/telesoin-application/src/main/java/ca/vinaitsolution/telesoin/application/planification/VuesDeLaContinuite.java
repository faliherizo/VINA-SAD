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
     *
     * @param memeTerritoire vrai si son port d'attache est au territoire de l'équipe de l'intervention (US-598)
     * @param trajetMinutes  le temps de trajet depuis sa visite précédente du jour, à défaut son port d'attache, par
     *                       le moteur de routes; {@code null} quand l'information n'est pas disponible (addenda 2, Q11)
     */
    public record VueRemplacant(String intervenant, boolean proposable, List<VueConflit> conflits,
                                boolean memeTerritoire, Long trajetMinutes) {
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
     * @param derogeable         vrai si une occurrence est bloquée et que la personne peut y déroger avec un motif
     *                           (US-585) : la dérogation demandée la ferait passer
     */
    public record VueApercu(String sortant, String entrant, String usager, String dateDEffet, boolean enBloc,
                            List<VueElement> elements, long transferables, long laissesEnPlace,
                            long avertissements, List<String> naturesNonOffertes, String jusquAu,
                            boolean derogeable) {
    }

    /**
     * Un transfert exécuté, et son rapport.
     *
     * @param jusquAu  dernier jour d'un transfert temporaire (US-584), ou {@code null} sans terme
     * @param retourDe le transfert temporaire que celui-ci rend, ou {@code null}
     * @param rendu    vrai si ce transfert temporaire a déjà été rendu à l'intervenant de retour
     */
    public record VueTransfert(String identifiant, String sortant, String entrant, String usager, String dateDEffet,
                               boolean enBloc, VueChoix motif, String precision, String motifDAcceptation,
                               String par, String le, long transferes, long laissesEnPlace,
                               List<VueElement> elements, String jusquAu, String retourDe, boolean rendu) {
    }

    /**
     * Ce que la continuité propose pour une absence (US-584, ADR-0186), selon le seuil de son type; rien n'est fait.
     *
     * @param jours         durée de l'absence, premier et dernier jour compris
     * @param seuil         seuil du type, en jours : au-delà, le transfert temporaire est proposé
     * @param voie          {@code TRANSFERT_TEMPORAIRE} ou {@code REAFFECTATION_A_L_OCCURRENCE}
     * @param reaffecterDu  premier jour à réaffecter occurrence par occurrence, ou {@code null}
     * @param transfererDu  premier jour du transfert temporaire proposé, ou {@code null}
     */
    public record VuePropositionDeContinuite(String absence, String intervenant, VueChoix type, String du, String au,
                                             long jours, int seuil, String voie, String reaffecterDu,
                                             String reaffecterAu, String transfererDu, String transfererAu) {
    }
}
