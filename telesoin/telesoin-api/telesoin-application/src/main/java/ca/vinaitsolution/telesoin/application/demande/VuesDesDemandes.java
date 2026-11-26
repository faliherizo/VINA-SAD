package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.organisation.VueChoix;
import java.time.Instant;
import java.util.List;

/**
 * Ce que les écrans des demandes lisent (ADR-0029). Une demande nomme toujours la personne, le service
 * et l'équipe en clair : une file qui n'afficherait que des identifiants obligerait à ouvrir chaque
 * ligne pour savoir laquelle presse.
 */
public final class VuesDesDemandes {

    private VuesDesDemandes() {
    }

    public record VueEquipe(String identifiant, String libelle) {
    }

    /** Une transition que la personne peut emprunter depuis l'état courant. */
    public record VueTransition(String code, String libelle, boolean motifExige) {
    }

    public record VueDemande(String identifiant, String usager, String nomUsager, VueChoix service,
                             VueChoix programme, String territoire, VueChoix provenance, VueChoix priorite,
                             boolean urgente, String objet, String elementsManquants, Instant recueA,
                             Instant echeance, boolean echue, VueEquipe equipe, String intervenant, String etat,
                             String libelleEtat, String nature, List<VueTransition> transitions,
                             Instant premiereInterventionA) {
    }

    /**
     * Les jalons du critère 2.3 et les délais écoulés depuis la réception, en minutes; un jalon non
     * atteint est absent, et son délai aussi.
     */
    public record VueJalons(Instant reception, Instant assignation, Instant premiereIntervention,
                            Instant priseEnCharge, Long minutesAvantAssignation,
                            Long minutesAvantPremiereIntervention, Long minutesAvantPriseEnCharge) {
    }

    /**
     * Un pas de l'historique, nommé dans les termes de la version du cycle que suit la demande; une
     * priorité ou une équipe citée l'est par son libellé.
     */
    public record VueEvenement(String nature, String etat, String libelleEtat, String transition,
                               String libelleTransition, String avant, String apres, String motif, String auteur,
                               Instant survenueA, Instant consigneA) {
    }

    /**
     * Une demande, ses jalons, son historique, et les plans d'intervention qui en découlent (critère 4.2, ADR-0124) —
     * ceux que la personne peut lire.
     */
    public record VueDetail(VueDemande demande, VueJalons jalons, List<VueEvenement> historique,
                            List<VuePlanIssu> plans) {
    }

    /** Un plan d'intervention qui découle de la demande : de quoi le nommer et y naviguer. */
    public record VuePlanIssu(String identifiant, String usager, String type, String titre) {
    }
}
