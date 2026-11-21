package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.application.servicerendu.VuesDesServicesRendus.VueValeur;
import java.time.LocalDate;
import java.util.List;

/**
 * Ce que l'écran du suivi des interventions reçoit (critères 5.6 et 3.5, ADR-0051) : des vues à plat, heures
 * locales de l'établissement, chaque état et chaque consigne en toutes lettres — l'écran n'a pas de couleur pour
 * seul signal. Un champ sans objet est {@code null}.
 */
public final class VuesDuSuiviDesInterventions {

    private VuesDuSuiviDesInterventions() {
    }

    /** Un état et son libellé, avec le nombre d'interventions qui y sont. */
    public record VueDecompte(String etat, String libelle, long nombre) {
    }

    /** Une consigne de sécurité en vigueur de l'usager (critère 3.5). */
    public record VueConsigne(String categorie, String texte) {
    }

    /** L'usager visé, s'il y en a un (une rencontre ou une coordination n'en ont pas). */
    public record VueUsager(String identifiant, String nom) {
    }

    /**
     * Une intervention suivie.
     *
     * @param etat      l'état dérivé (critère 5.6), toujours avec son libellé
     * @param statut    le libellé du statut de réalisation constaté, s'il y a un constat (référentiel de
     *                  l'établissement : « Refusé à la porte »…)
     * @param deplacee  vrai si l'occurrence a été déplacée à une autre période
     */
    public record VueInterventionSuivie(String occurrence, LocalDate jour, String debut, String fin, VueValeur mode,
                                        VueValeur service, VueUsager usager, List<String> participants, String etat,
                                        String libelleEtat, String statut, boolean deplacee,
                                        List<VueConsigne> consignes) {
    }

    /**
     * Le suivi des interventions d'une équipe sur une période.
     *
     * @param intervenants les intervenants que l'on peut choisir : membres de l'équipe et participants
     * @param decompte     chaque état avec son nombre, zéro compris, après le filtre d'intervenant
     * @param total        le nombre d'interventions retenues par le filtre d'intervenant, avant celui d'état
     */
    public record VueSuiviDesInterventions(LocalDate du, LocalDate au, String equipe, String etat, String intervenant,
                                           List<VueValeur> equipes, List<VueValeur> etats, List<String> intervenants,
                                           List<VueDecompte> decompte, long total,
                                           List<VueInterventionSuivie> interventions) {
    }
}
