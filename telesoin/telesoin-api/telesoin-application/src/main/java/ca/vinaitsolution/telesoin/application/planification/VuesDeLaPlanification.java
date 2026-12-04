package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import java.util.List;

/**
 * Ce que l'agenda et la planification montrent (critères 5.2, 5.3 et 5.8, ADR-0040). Heures et jours sont
 * déjà mis en forme au fuseau de l'établissement, et chaque statut est écrit en toutes lettres : l'écran
 * n'a ni fuseau à connaître ni couleur pour seul signal.
 */
public final class VuesDeLaPlanification {

    private VuesDeLaPlanification() {
    }

    /** Une valeur de référentiel telle que l'écran la montre. */
    public record VueChoix(String id, String code, String libelle) {
    }

    public record VueUsager(String identifiant, String nom) {
    }

    /** Un participant et, s'il en a, les avertissements acceptés pour l'assigner, avec leur motif. */
    public record VueParticipant(String intervenant, String motifDAcceptation, List<String> avertissementsAcceptes) {
    }

    /**
     * Une occurrence à l'agenda.
     *
     * @param debutLocal début en heure locale ISO (« 2026-11-24T09:00 »), pour qu'un formulaire la reprenne
     * @param statut     {@code PREVUE}, {@code DEPLACEE}, {@code SUSPENDUE} ou {@code ANNULEE}, toujours avec
     *                   son libellé
     * @param remplacements les participants remplacés, avec leur remplaçant et le motif (ADR-0044)
     * @param consignes  les consignes de sécurité en vigueur de l'usager (critère 3.5, ADR-0051); vide si
     *                   l'usager n'en a pas, ou si la personne ne peut pas les lire
     */
    public record VueOccurrence(String identifiant, String intervention, String jour, String debut, String fin,
                                String debutLocal, int dureeMinutes, VueChoix mode, VueChoix service,
                                VueChoix priorite, String lieu, VueUsager usager, VueChoix equipe,
                                List<VueParticipant> participants, List<String> competencesRequises, String statut,
                                String libelleStatut, String motifAnnulation, String recurrence,
                                List<VueRemplacement> remplacements, List<VueConsigne> consignes) {
    }

    /** Une consigne de sécurité en vigueur : sa catégorie et son texte, en toutes lettres (critère 3.5). */
    public record VueConsigne(String categorie, String texte) {
    }

    /** Un participant remplacé (critères 2.7 et 5.5, ADR-0044) : par qui, pourquoi, décidé par qui et quand. */
    public record VueRemplacement(String intervenant, String remplacant, String motif, String precision,
                                  String par, String le) {
    }

    /**
     * Un déplacement d'occurrence consigné (critères 5.3 et 5.5, ADR-0184) : la période quittée et la nouvelle, en
     * heure locale de l'établissement, qui l'a décidé et quand, le motif qui accepte ses conflits et ces conflits.
     *
     * @param derogation vrai si l'un de ses conflits était bloquant : levé par dérogation (US-585)
     */
    public record VueDeplacementConsigne(String quitte, String nouvelle, String par, String le, String motif,
                                         boolean derogation, List<VueConflit> conflits) {
    }

    public record VueJour(String date, String libelle, List<VueOccurrence> occurrences) {
    }

    /**
     * Un agenda sur un jour ou une semaine.
     *
     * @param portee  ce qu'il montre : « Mon agenda », un intervenant ou une équipe
     */
    public record VueAgenda(String portee, String vue, String du, String au, String fuseau, List<VueJour> jours) {
    }

    /** Une intervention planifiée, et ses occurrences. */
    public record VueIntervention(String identifiant, String recurrence, String regleRfc5545,
                                  List<VueOccurrence> occurrences) {
    }

    /** Un conflit relevé à l'assignation, dit en toutes lettres. */
    public record VueConflit(String intervenant, String nature, String gravite, String libelle, String detail) {
    }

    /**
     * Les occurrences assignées, et les conflits acceptés pour le faire : avertissements, et conflits bloquants levés
     * par dérogation (US-585), que leur gravité distingue. Le journal en reçoit la liste.
     */
    public record VueAssignation(List<VueOccurrence> occurrences, List<VueConflit> avertissementsAcceptes)
            implements PrecisionAuJournal {

        @Override
        public String precisionAuJournal() {
            return ConflitsAuJournal.precision(ConflitsAuJournal.titreDesAcceptes(avertissementsAcceptes),
                    avertissementsAcceptes);
        }
    }

    /**
     * Une occurrence déplacée, et les conflits acceptés pour la déplacer (US-585) : seule l'occurrence part à l'écran,
     * les conflits vont au journal — un déplacement ne réécrit pas ses participants.
     */
    public record VueDeplacement(VueOccurrence occurrence, List<VueConflit> conflitsAcceptes)
            implements PrecisionAuJournal {

        public VueDeplacement {
            conflitsAcceptes = List.copyOf(conflitsAcceptes);
        }

        @Override
        public String precisionAuJournal() {
            return ConflitsAuJournal.precision(ConflitsAuJournal.titreDesAcceptes(conflitsAcceptes), conflitsAcceptes);
        }
    }

    /** Une équipe que l'on peut consulter ou planifier, et ses membres. */
    public record VueEquipe(String identifiant, String libelle, List<String> membres) {
    }

    /**
     * Une compétence reconnue.
     *
     * @param valideJusquau dernier jour de validité (« 2027-03-01 »), ou {@code null} : sans échéance (US-582)
     * @param echue         vrai si sa date de validité est passée au calendrier de l'établissement
     */
    public record VueCompetence(String id, String code, String libelle, String attribueePar, String attribueeA,
                                String valideJusquau, boolean echue) {
    }

    /**
     * Une ligne du relevé des échéances (US-582) : qui, quelle compétence, jusqu'à quand, et où elle en est.
     *
     * @param etat  {@code ECHUE} ou {@code A_ECHOIR}
     * @param jours jours avant la date de validité; négatif si elle est passée
     */
    public record VueEcheance(String intervenant, String competence, String code, String libelle,
                              String valideJusquau, String etat, long jours) {
    }

    /** Le relevé des échéances des compétences, au jour dit, sur l'horizon choisi (US-582). */
    public record VueEcheances(String aujourdHui, int horizon, List<VueEcheance> echeances) {
    }

    public record VueCompetences(String intervenant, List<VueCompetence> competences) {
    }
}
