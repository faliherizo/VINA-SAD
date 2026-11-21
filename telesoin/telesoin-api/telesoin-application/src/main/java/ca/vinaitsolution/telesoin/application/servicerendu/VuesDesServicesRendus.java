package ca.vinaitsolution.telesoin.application.servicerendu;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Ce que l'écran des services rendus reçoit (ADR-0043) : des vues à plat, heures locales de l'établissement,
 * libellés résolus. Un champ sans objet est {@code null}.
 */
public final class VuesDesServicesRendus {

    private VuesDesServicesRendus() {
    }

    /** Une valeur de référentiel : son identifiant et son libellé français. */
    public record VueValeur(String id, String libelle) {
    }

    /** Un statut proposé, et la nature qu'il déclare. */
    public record VueStatut(String id, String libelle, String nature) {
    }

    /** Un motif proposé, et s'il exige une précision. */
    public record VueMotif(String id, String libelle, boolean precisionExigee) {
    }

    /** Les listes de la saisie, et la règle de justification de l'établissement. */
    public record VueChoix(List<VueStatut> statuts, List<VueMotif> motifs, List<VueValeur> taches,
                           List<VueValeur> services, List<String> naturesAJustifier) {
    }

    /** Une occurrence prévue, ce qui en a été confirmé, et ce que la personne peut y faire. */
    public record VueOccurrence(String occurrence, LocalDate jour, LocalDateTime debut, LocalDateTime fin,
                                String usager, String equipe, VueValeur service, String lieu, long dureeMinutes,
                                boolean annulee, List<String> intervenants, List<String> mecanismes,
                                boolean peutProposer, boolean peutApprouver, VueServiceRendu serviceRendu,
                                List<VueEcart> ecarts, VueChoix choix) {
    }

    /** Un service rendu et toutes ses versions, la plus récente en dernier. */
    public record VueServiceRendu(String identifiant, String occurrence, List<VueVersion> versions,
                                  Integer correctionEnAttente) {
    }

    /** Une version : ce qu'elle affirme, qui l'a signée, et où elle en est. */
    public record VueVersion(int numero, String situation, VueValeur statut, String nature, VueValeur service,
                             LocalDateTime debut, LocalDateTime fin, Long dureeMinutes, String lieu,
                             List<VueValeur> taches, VueValeur motif, String precision, String auteur, Instant le,
                             String mecanisme, String provenance, String motifDeCorrection, VueDecision decision) {
    }

    /** La décision sur une correction. */
    public record VueDecision(boolean approuvee, String par, Instant le, String motif) {
    }

    /** Une correction qui attend son approbation, à côté de ce qui vaut. */
    public record VueCorrection(String serviceRendu, String occurrence, LocalDate jour, String usager,
                                String equipe, VueVersion enVigueur, VueVersion proposee, boolean peutDecider) {
    }

    /** Une occurrence d'un mandat du partenaire, à confirmer ou déjà confirmée (critère 8.5, ADR-0047). */
    public record VueOccurrenceDuMandat(String occurrence, LocalDate jour, LocalDateTime debut, String usager,
                                        VueValeur service, boolean confirmee) {
    }

    /** Un écart signalé par le rapprochement. */
    public record VueEcart(String nature, String libelle) {
    }

    /** Une occurrence qui fait écart. */
    public record VueLigneDEcart(String occurrence, LocalDate jour, LocalDateTime debut, String usager,
                                 String equipe, VueValeur service, List<String> intervenants, String statut,
                                 List<VueEcart> ecarts) {
    }

    /** La file des écarts d'une période. */
    public record VueEcarts(LocalDate du, LocalDate au, String equipe, List<VueValeur> equipes,
                            int occurrencesRapprochees, List<VueLigneDEcart> lignes) {
    }
}
