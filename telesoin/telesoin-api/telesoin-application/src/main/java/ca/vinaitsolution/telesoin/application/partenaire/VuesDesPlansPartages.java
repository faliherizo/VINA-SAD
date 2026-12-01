package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueChoix;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Les vues des partenaires nommés aux plans et des plans qu'ils lisent au portail (addenda 1, Q18; ADR-0178). Un
 * écran ne montre jamais un identifiant à la place d'un nom.
 */
public final class VuesDesPlansPartages {

    private VuesDesPlansPartages() {
    }

    /**
     * Le plan, du côté de l'établissement.
     *
     * @param admetDesPartenaires  vrai si son type engage des partenaires hors de l'établissement (intersectoriel)
     * @param usagerAdmetLePartage vrai si l'usager admet aujourd'hui le partage avec les partenaires (ADR-0028)
     */
    public record VuePlan(String plan, String type, String titre, boolean admetDesPartenaires,
                          boolean usagerAdmetLePartage) {
    }

    public record VueRetrait(String par, Instant le, String motif) {
    }

    /** Un accès en lecture seule, son état à ce jour et, s'il y a lieu, son retrait. */
    public record VueAcces(String identifiant, String portee, LocalDate jusquAu, String accordePar,
                           Instant accordeLe, String etat, VueRetrait retrait) {
    }

    /**
     * Ce que les règles du type du partenaire permettent (ADR-0141) : lire les plans au portail, et le plan complet.
     */
    public record VueReglesDuType(boolean ouvreLesPlans, boolean montreLePlanComplet) {
    }

    /** Un partenaire nommé au plan, avec ses accès successifs. */
    public record VueNomination(String identifiant, VueChoix partenaire, VueChoix type, String role,
                                String personneRessource, String nommePar, Instant nommeLe, VueRetrait retrait,
                                VueReglesDuType regles, List<VueAcces> acces) {
    }

    /** Un partenaire actif du répertoire qu'on peut nommer, et les comptes qui lui sont rattachés. */
    public record VuePartenairePossible(String identifiant, String nom, VueChoix type, List<String> comptes,
                                        VueReglesDuType regles) {
    }

    /** Une lecture du plan par un partenaire, depuis son portail. */
    public record VueConsultation(Instant le, String partenaire, String compte, int version) {
    }

    /** Les partenaires du plan, leurs accès, leurs lectures, et ceux qu'on peut encore nommer. */
    public record VuePartenairesDuPlan(VuePlan plan, List<VueNomination> nominations,
                                       List<VueConsultation> consultations, List<VuePartenairePossible> possibles,
                                       int dureeMaximaleEnJours) {
    }

    /** Un plan ouvert au partenaire, tel que son portail le liste. */
    public record VuePlanAuPortail(String acces, String usager, String type, String titre, String role,
                                   LocalDate jusquAu, String portee) {
    }

    /** Un élément du plan, en lecture seule. */
    public record VueElementPartage(String problematique, String objectif, String moyens, List<String> responsables,
                                    LocalDate echeance, String etat, String resultatAttendu) {
    }

    /**
     * La version en vigueur du plan, telle que le partenaire la lit.
     *
     * @param planComplet vrai si le partenaire lit tous les éléments; faux s'il ne lit que ceux qui le concernent
     */
    public record VuePlanPartage(VuePlanAuPortail plan, int version, LocalDate enVigueurLe,
                                 List<VueElementPartage> elements, boolean planComplet) {
    }

    /** La nomination d'un partenaire au plan. */
    public record CommandeNomination(String partenaire, String role, String personneRessource) {
    }

    /** L'accès en lecture seule à accorder : sa portée et sa date de fin. */
    public record CommandeAcces(String portee, LocalDate jusquAu) {
    }
}
