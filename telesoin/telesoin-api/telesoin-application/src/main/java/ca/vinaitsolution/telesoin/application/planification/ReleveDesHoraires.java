package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.PrecisionAuJournal;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import java.time.Instant;
import java.util.List;

/**
 * Une page du relevé des horaires, au format publié {@value ReleverLesHoraires#FORMAT} version
 * {@value ReleverLesHoraires#VERSION} (critère 17.6; ADR-0230; schéma {@code releve/horaires-v1.schema.json}).
 *
 * <p>Les dates et les heures sont écrites en texte, au calendrier de l'établissement (« 2026-12-11 », « 09:00 »), et
 * chaque période l'est aussi en horodatage ISO 8601 avec son décalage : le fichier se lit sans la solution, par une
 * personne comme par un tableur, de part et d'autre d'un changement d'heure.
 *
 * @param client    le client de l'API externe qui a relevé, tel que l'émetteur le nomme
 * @param produitLe l'instant du relevé
 * @param fuseau    le fuseau de l'établissement, où se lisent les dates et les heures
 */
public record ReleveDesHoraires(String format, String version, String etablissement, String client, Instant produitLe,
                                String fuseau, Fenetre fenetre, Pagination page, List<VueRendezVous> rendezVous)
        implements PrecisionAuJournal {

    /** Les jours couverts, bornes comprises. */
    public record Fenetre(String du, String au) {
    }

    /**
     * Où se situe cette page.
     *
     * @param numero   le rang de la page, à partir de 0
     * @param elements les rendez-vous de cette page
     * @param total    les rendez-vous de la fenêtre entière
     * @param pages    les pages qu'il faut lire pour les avoir tous
     * @param suivante vrai s'il reste une page à lire après celle-ci
     */
    public record Pagination(int numero, int taille, int elements, long total, long pages, boolean suivante) {

        static Pagination de(PageDeReleve page, int elements, long total) {
            long pages = page.pagesPour(total);
            return new Pagination(page.numero(), page.taille(), elements, total, pages, page.numero() + 1L < pages);
        }
    }

    /**
     * Un rendez-vous relevé.
     *
     * @param date             le jour, au calendrier de l'établissement (AAAA-MM-JJ)
     * @param debut            l'heure de début prévue (HH:MM)
     * @param fin              l'heure de fin prévue (HH:MM)
     * @param horodatageDebut  le début en ISO 8601, avec le décalage de l'établissement
     * @param horodatageFin    la fin en ISO 8601, avec le décalage de l'établissement
     * @param statut           PREVU, DEPLACE, SUSPENDU ou ANNULE
     * @param affectations     les intervenants affectés, sans ceux qu'on a remplacés
     * @param usager           l'usager visé, absent d'une rencontre sans usager
     * @param lieu             le lieu de l'intervention, tel que planifié
     * @param taches           les tâches de suivi encore ouvertes de l'usager
     */
    public record VueRendezVous(String identifiant, String intervention, String date, String debut, String fin,
                                String horodatageDebut, String horodatageFin, int dureeMinutes, String statut,
                                String libelleStatut, VueEquipe equipe, List<VueAffectation> affectations,
                                VueUsager usager, String lieu, VueChoix service, VueChoix mode, List<VueTache> taches) {
    }

    public record VueEquipe(String identifiant, String libelle) {
    }

    /** Un intervenant affecté; son nom est absent si aucun compte ne le porte. */
    public record VueAffectation(String intervenant, String nom) {
    }

    /** L'usager, et l'adresse où il reçoit ses services; l'adresse est absente si sa fiche n'en a aucune. */
    public record VueUsager(String identifiant, String nom, String prenom, VueAdresse adresse) {
    }

    /**
     * L'adresse de l'usager : son lieu de prestation, ou à défaut la première de sa fiche.
     *
     * @param enClair l'adresse en une ligne, telle qu'on l'écrit sur une enveloppe
     */
    public record VueAdresse(String enClair, String adresseCivique, String complement, String municipalite,
                             String province, String codePostal, String indications) {
    }

    /** Une valeur de référentiel : son code stable et son libellé français. */
    public record VueChoix(String code, String libelle) {
    }

    /** Une tâche de suivi ouverte; l'échéance en ISO 8601, au décalage de l'établissement. */
    public record VueTache(String identifiant, String libelle, String echeance, String etat, String assigneeA) {
    }

    @Override
    public String precisionAuJournal() {
        return "client " + client + " · du " + fenetre.du() + " au " + fenetre.au() + " · page "
                + (page.numero() + 1) + " sur " + page.pages() + " · " + page.elements() + " rendez-vous sur "
                + page.total();
    }
}
