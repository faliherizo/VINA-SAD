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

    /**
     * Les listes de la saisie, et la règle de justification de l'établissement.
     *
     * @param modesDeRealisation les modes de réalisation actifs (addenda 3, Q19; ADR-0233)
     */
    public record VueChoix(List<VueStatut> statuts, List<VueMotif> motifs, List<VueValeur> taches,
                           List<VueValeur> services, List<String> naturesAJustifier,
                           List<VueValeur> modesDeRealisation) {
    }

    /** Une occurrence prévue, ce qui en a été confirmé, et ce que la personne peut y faire. */
    public record VueOccurrence(String occurrence, LocalDate jour, LocalDateTime debut, LocalDateTime fin,
                                String usager, String equipe, VueValeur service, String lieu, long dureeMinutes,
                                boolean annulee, List<String> intervenants, List<String> mecanismes,
                                boolean peutProposer, boolean peutApprouver, VueServiceRendu serviceRendu,
                                List<VueEcart> ecarts, VueChoix choix, VueSignatureSurPlace signatureSurPlace) {
    }

    /**
     * La signature de l'usager sur place qu'offre l'établissement (ADR-0209) : le fournisseur et l'origine de son
     * interface intégrée. Absente si l'établissement n'en a retenu aucune, ou si la personne ne peut faire signer.
     */
    public record VueSignatureSurPlace(String fournisseur, String origine) {
    }

    /** Un service rendu et toutes ses versions, la plus récente en dernier. */
    public record VueServiceRendu(String identifiant, String occurrence, List<VueVersion> versions,
                                  Integer correctionEnAttente) {
    }

    /**
     * Une version : ce qu'elle affirme, qui l'a signée, et où elle en est.
     *
     * @param modeDeRealisation le mode de réalisation d'un service rendu (addenda 3, Q19; ADR-0233); {@code null} s'il
     *                          n'a pas été précisé, ou si le service n'a pas eu lieu
     */
    public record VueVersion(int numero, String situation, VueValeur statut, String nature, VueValeur service,
                             LocalDateTime debut, LocalDateTime fin, Long dureeMinutes, String lieu,
                             List<VueValeur> taches, VueValeur motif, String precision, String auteur, Instant le,
                             String mecanisme, String provenance, String motifDeCorrection, VueDecision decision,
                             VuePreuve preuve, VueValeur modeDeRealisation) {
    }

    /**
     * La preuve du mécanisme de confirmation (ADR-0103) : une seule de ses trois parties est remplie, celle du
     * mécanisme de la version.
     */
    public record VuePreuve(VueSignatureDeLUsager signature, VuePosition position, VueAppel appel) {
    }

    /**
     * La signature de l'usager : qui, son tracé (absent s'il a tapé son nom), le récapitulatif signé, et le sceau.
     *
     * @param integre   vrai si le récapitulatif relu a encore l'empreinte que le sceau atteste
     * @param enveloppe l'enveloppe du fournisseur, si l'usager a signé sur place dans sa session (ADR-0209)
     */
    public record VueSignatureDeLUsager(String signataire, String qualite, String trace, String recapitulatif,
                                        String empreinte, String fournisseur, boolean horodate, Instant scelleLe,
                                        boolean integre, String enveloppe) {
    }

    /** Le constat de position, sans coordonnées : la distance arrondie, s'il y a eu mesure, et la tolérance. */
    public record VuePosition(String constat, Integer distanceMetres, int toleranceMetres) {
    }

    /** L'appel consigné; qui a appelé est l'auteur de la version. */
    public record VueAppel(LocalDateTime appeleLe, boolean joint, String interlocuteur, String issue) {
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

    /** Une ligne de facture de prestataire, telle que la file des écarts la montre (critère 7.4, ADR-0071). */
    public record VueFacturee(String facture, String prestataire, int rang, List<String> ecarts) {
    }

    /** Une ligne facturée pour un usager de la file, sans occurrence qu'elle facture (critère 7.4, ADR-0071). */
    public record VueFactureeSansOccurrence(String facture, String prestataire, int rang, LocalDate jour,
                                            String usager, String service, List<String> ecarts) {
    }

    /** Une occurrence qui fait écart, et les lignes de factures qui la facturent. */
    public record VueLigneDEcart(String occurrence, LocalDate jour, LocalDateTime debut, String usager,
                                 String equipe, VueValeur service, List<String> intervenants, String statut,
                                 List<VueEcart> ecarts, List<VueFacturee> facturees) {
    }

    /** La file des écarts d'une période; le facturé sans occurrence des usagers de la file, à part. */
    public record VueEcarts(LocalDate du, LocalDate au, String equipe, List<VueValeur> equipes,
                            int occurrencesRapprochees, List<VueLigneDEcart> lignes,
                            List<VueFactureeSansOccurrence> factureesSansOccurrence) {
    }
}
