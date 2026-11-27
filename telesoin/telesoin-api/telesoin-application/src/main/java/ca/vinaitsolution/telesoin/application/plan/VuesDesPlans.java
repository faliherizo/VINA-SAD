package ca.vinaitsolution.telesoin.application.plan;

import ca.vinaitsolution.telesoin.application.questionnaire.DimensionsDeCiblage;
import ca.vinaitsolution.telesoin.domain.plan.DemandesDOrigine.DemandeDOrigine;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Ce que les écrans lisent d'un plan d'intervention (critères 4.2 et 4.11). Tout y est dit en clair —
 * états, situations, natures de changement —, pour qu'aucun écran n'ait à s'en remettre à une couleur.
 */
public final class VuesDesPlans {

    private VuesDesPlans() {
    }

    /** Un type de plan proposé à l'ouverture, avec ce que ses attributs décident. */
    public record VueTypeDePlan(String identifiant, String libelle, boolean interdisciplinaire, boolean intersectoriel,
                                String professionResponsable) {
    }

    /**
     * Un type de plan examiné à l'ouverture pour une personne et un usager (ADR-0056) : proposé, ou non et
     * pourquoi — champ d'exercice (critère 4.1) ou ciblage (critère 4.9) —, en clair.
     */
    public record VueTypePropose(VueTypeDePlan type, boolean propose, List<String> motifs) {
    }

    /**
     * Le ciblage d'un type de plan (critère 4.9, ADR-0056) : les codes nommés par dimension, vides s'il est
     * proposé à tous, et qui l'a défini.
     */
    public record VueCiblage(String type, String libelle, boolean actif, Map<String, Set<String>> dimensions,
                             String definiPar, Instant definiA) {
    }

    /** Ce que l'écran de ciblage lit : les valeurs que chaque dimension peut nommer, et les ciblages définis. */
    public record VueCiblages(Map<String, List<DimensionsDeCiblage.Option>> dimensions, List<VueCiblage> types) {
    }

    public record VueResponsable(String nature, String natureEnClair, String reference, String libelle) {
    }

    /** Un élément du plan; {@code cle} est stable d'une version à l'autre. */
    public record VueElement(String cle, VueIntention intention, List<VueResponsable> responsables,
                             VueSuivi suivi) {
    }

    /**
     * @param problemeDeSante        identifiant du problème du dossier visé, {@code null} sans lien
     * @param problemeDeSanteLibelle son libellé au dossier, tel qu'on le lit aujourd'hui
     */
    public record VueIntention(String problematique, String problemeDeSante, String problemeDeSanteLibelle,
                               String objectif, String moyens) {
    }

    public record VueSuivi(LocalDate echeance, String resultatAttendu, String resultatAtteint, String etat,
                           String etatEnClair, String motifDeCessation) {
    }

    /**
     * Une version dans la chronologie : quand elle est entrée en vigueur, qui l'a enregistrée, sa situation
     * aujourd'hui, et ce qu'elle a changé par rapport à la précédente.
     */
    public record VueVersionResumee(int numero, LocalDate enVigueurLe, String auteur, Instant enregistreeA,
                                    String motif, String situation, String situationEnClair, Bilan bilan) {
    }

    /** Nombre d'éléments ajoutés, modifiés, atteints et cessés par une version. */
    public record Bilan(long ajouts, long modifications, long atteints, long cessations) {
    }

    /** Une version : ses éléments, et ses inscriptions en registre si le plan suit un gabarit (ADR-0142). */
    public record VueVersion(VueVersionResumee resume, List<VueElement> elements,
                             List<VuesDesGabarits.VueInscription> inscriptions) {
    }

    /**
     * Un plan, sa chronologie (la plus récente d'abord) et la version à lire d'abord : celle qui est en
     * vigueur, ou la plus récente si aucune ne l'est encore.
     *
     * @param demandeDeService la demande de services d'où découle le plan, {@code null} s'il n'en découle d'aucune
     * @param versionEnVigueur numéro de la version en vigueur aujourd'hui, {@code null} si aucune
     * @param gabarit          la version du gabarit que le plan suit, {@code null} pour un plan en forme libre
     */
    public record VuePlan(String identifiant, VueTypeDePlan type, String titre, VueDemandeDOrigine demandeDeService,
                          Integer versionEnVigueur, List<VueVersionResumee> chronologie, VueVersion courante,
                          VuesDesGabarits.VueGabarit gabarit) {

        /** Le même plan, sa demande d'origine nommée telle que la personne peut la lire. */
        VuePlan avecDemande(VueDemandeDOrigine demande) {
            return new VuePlan(identifiant, type, titre, demande, versionEnVigueur, chronologie, courante, gabarit);
        }

        /** Le même plan, avec le gabarit qu'il suit. */
        VuePlan avecGabarit(VuesDesGabarits.VueGabarit suivi) {
            return new VuePlan(identifiant, type, titre, demandeDeService, versionEnVigueur, chronologie, courante,
                    suivi);
        }
    }

    /**
     * Une demande de services d'où un plan découle, ou qu'une ouverture peut viser (critère 4.2, ADR-0124).
     *
     * @param libelle le service demandé et l'objet abrégé; {@code null}, comme l'état et la réception, quand la
     *                personne ne peut pas lire la demande ({@code lisible} faux) : seul l'identifiant reste
     */
    public record VueDemandeDOrigine(String identifiant, String libelle, String etat, Instant recueA,
                                     boolean lisible) {

        static VueDemandeDOrigine de(DemandeDOrigine demande) {
            return new VueDemandeDOrigine(demande.identifiant().toString(), demande.libelle(), demande.etat(),
                    demande.recueA(), true);
        }

        static VueDemandeDOrigine illisible(UUID demande) {
            return new VueDemandeDOrigine(demande.toString(), null, null, null, false);
        }
    }

    /** Une ligne de la liste des plans d'un usager. */
    public record VueResumeDuPlan(String identifiant, String type, String titre, String ouvertPar, Instant ouvertA,
                                  Integer versionEnVigueur, int derniereVersion, Instant reviseA, long elementsActifs) {
    }

    public record VueEcart(String champ, String libelle, String avant, String apres) {
    }

    public record VueChangement(String element, String nature, String natureEnClair, String objectif,
                                List<VueEcart> ecarts) {
    }

    public record VueComparaison(VueVersionResumee de, VueVersionResumee a, boolean dateDEntreeEnVigueurChangee,
                                 List<VueChangement> changements,
                                 List<VuesDesGabarits.VueChangementDInscription> inscriptions) {
    }

    /** Ce qu'un élément du plan peut nommer comme responsable dans l'établissement. */
    public record VueResponsablesPossibles(List<VueOption> equipes, List<VueOption> intervenants) {
    }

    public record VueOption(String reference, String libelle) {
    }
}
