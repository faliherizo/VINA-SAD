package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Ce que les écrans des horaires reçoivent (ADR-0033). Les heures y sont <strong>locales</strong>, au
 * fuseau de l'établissement, déjà mises en forme (« 08:00 », « 24:00 » pour une fin à minuit) : l'écran
 * n'a pas à refaire le calcul des fuseaux, et deux postes réglés sur des fuseaux différents affichent la
 * même chose. Chaque statut porte son libellé, pour que l'information ne tienne jamais à une couleur.
 */
public final class VuesDesHoraires {

    /** Toute la période prévue est disponible. */
    public static final String DISPONIBLE = "DISPONIBLE";
    /** Une absence retire une partie du temps prévu. */
    public static final String PARTIEL = "PARTIEL";
    /** Aucun temps disponible : absence sur tout le temps prévu, ou sur un jour sans quart. */
    public static final String ABSENT = "ABSENT";
    /** Aucun quart prévu, aucune absence. */
    public static final String AUCUN_QUART = "AUCUN_QUART";

    private VuesDesHoraires() {
    }

    public record VuePause(String debut, String fin) {
    }

    public record VuePlage(String debut, String fin, boolean finLeLendemain, List<VuePause> pauses) {
    }

    public record VueQuart(String jour, String libelleJour, VuePlage plage) {
    }

    public record VueSecteur(String code, String libelle, boolean actif) {
    }

    /** Une version d'horaire; {@code statut} vaut EN_VIGUEUR, A_VENIR ou REMPLACEE. */
    public record VueVersion(String identifiant, int version, LocalDate dateEffet, String auteur, Instant consigneA,
                             String statut, String libelleStatut, List<VueQuart> quarts, List<VueSecteur> secteurs) {
    }

    public record VueException(String identifiant, LocalDate date, List<VuePlage> plages, String motif, String auteur,
                               boolean annulee, String motifAnnulation) {
    }

    public record VueAbsence(String identifiant, String intervenant, VueChoix type, Instant debut, Instant fin,
                             String periode, String motif, String declareePar, boolean annulee,
                             String motifAnnulation) {
    }

    /** Une période d'un jour, en heures locales. */
    public record VuePeriode(String debut, String fin) {
    }

    public record VueAbsenceDuJour(String type, String debut, String fin) {
    }

    /** Un jour de la semaine d'un intervenant : son statut, ses heures disponibles, ses absences. */
    public record VueJour(LocalDate date, String libelle, String statut, String libelleStatut,
                          List<VuePeriode> disponibles, List<VueAbsenceDuJour> absences) {
    }

    public record VuePortDAttache(String code, String libelle, String codeTerritoire) {
    }

    /** L'horaire d'un intervenant et sa semaine; {@code heuresDisponibles} est la somme de la semaine. */
    public record VueHoraire(String intervenant, VuePortDAttache portDAttache, String fuseau, LocalDate semaine,
                             String heuresPrevues, String heuresDisponibles, List<VueJour> jours,
                             List<VueVersion> versions, List<VueException> exceptions, List<VueAbsence> absences) {
    }

    public record VueIntervenant(String identifiant, List<String> equipes, VuePortDAttache portDAttache) {
    }

    public record VueEquipe(String identifiant, String libelle) {
    }

    /** Un membre de l'équipe un jour donné. */
    public record VueMembreDuJour(String intervenant, String statut, String libelleStatut,
                                  List<VuePeriode> disponibles, List<VueAbsenceDuJour> absences) {
    }

    public record VueJourDEquipe(LocalDate date, String libelle, int disponibles, List<VueMembreDuJour> membres) {
    }

    /** La semaine d'une équipe, du lundi au dimanche, une liste par jour. */
    public record VueSemaineDEquipe(VueEquipe equipe, String fuseau, LocalDate du, LocalDate au,
                                    List<VueJourDEquipe> jours) {
    }
}
