package ca.vinaitsolution.telesoin.application.plan;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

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

    public record VueVersion(VueVersionResumee resume, List<VueElement> elements) {
    }

    /**
     * Un plan, sa chronologie (la plus récente d'abord) et la version à lire d'abord : celle qui est en
     * vigueur, ou la plus récente si aucune ne l'est encore.
     *
     * @param versionEnVigueur numéro de la version en vigueur aujourd'hui, {@code null} si aucune
     */
    public record VuePlan(String identifiant, VueTypeDePlan type, String titre, String demandeDeService,
                          Integer versionEnVigueur, List<VueVersionResumee> chronologie, VueVersion courante) {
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
                                 List<VueChangement> changements) {
    }

    /** Ce qu'un élément du plan peut nommer comme responsable dans l'établissement. */
    public record VueResponsablesPossibles(List<VueOption> equipes, List<VueOption> intervenants) {
    }

    public record VueOption(String reference, String libelle) {
    }
}
