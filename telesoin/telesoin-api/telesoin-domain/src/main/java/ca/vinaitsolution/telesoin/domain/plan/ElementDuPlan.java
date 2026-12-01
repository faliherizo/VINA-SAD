package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Un élément d'un plan d'intervention (critère 4.2 du Devis) : une problématique, l'objectif visé, les
 * moyens retenus, qui les porte, pour quand, et ce qui en est résulté.
 *
 * <p>La {@code cle} est stable d'une version à l'autre : c'est elle qui permet de dire qu'un objectif
 * a été modifié, atteint ou cessé plutôt que remplacé par un autre (critère 4.11).
 */
public record ElementDuPlan(UUID cle, Intention intention, List<Responsable> responsables, Suivi suivi) {

    static final int RESPONSABLES_MAXIMUM = 10;

    /**
     * Ce que l'élément vise.
     *
     * @param problemeDeSante problème de la liste des problèmes du dossier auquel l'élément répond, s'il y
     *                        a lieu; la problématique reste écrite en clair, le lien ne la remplace pas
     */
    public record Intention(String problematique, Optional<UUID> problemeDeSante, String objectif, String moyens) {

        public Intention {
            problematique = TexteDuPlan.exiger(problematique, "La problématique", 1000);
            problemeDeSante = Objects.requireNonNullElse(problemeDeSante, Optional.empty());
            objectif = TexteDuPlan.exiger(objectif, "L'objectif", 1000);
            moyens = TexteDuPlan.exiger(moyens, "Les moyens ou interventions", 2000);
        }
    }

    /** Résultat attendu, fixé avec l'objectif, et résultat atteint, constaté au fil des révisions. */
    public record Resultats(Optional<String> attendu, Optional<String> atteint) {

        public Resultats {
            attendu = TexteDuPlan.facultatif(attendu, "Le résultat attendu", 1000);
            atteint = TexteDuPlan.facultatif(atteint, "Le résultat atteint", 1000);
        }
    }

    /**
     * Où en est l'élément. Un élément atteint dit ce qui a été atteint; un élément cessé dit pourquoi,
     * et seul un élément cessé porte un motif de cessation.
     */
    public record Suivi(Optional<LocalDate> echeance, Resultats resultats, EtatDeLElement etat,
                        Optional<String> motifDeCessation) {

        public Suivi {
            echeance = Objects.requireNonNullElse(echeance, Optional.empty());
            resultats = Objects.requireNonNullElse(resultats, new Resultats(Optional.empty(), Optional.empty()));
            if (etat == null) {
                throw new RegleMetierViolee("refus.domaine.plan.indiquez-si-element-actif-atteint-cesse",
                        "Indiquez si l'élément est actif, atteint ou cessé.");
            }
            motifDeCessation = TexteDuPlan.facultatif(motifDeCessation, "Le motif de cessation", 500);
            exigerLaCoherence(etat, resultats, motifDeCessation);
        }

        private static void exigerLaCoherence(EtatDeLElement etat, Resultats resultats, Optional<String> motif) {
            if (etat == EtatDeLElement.CESSE && motif.isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.plan.element-cesse-dit-pourquoi-indiquez-motif",
                        "Un élément cessé dit pourquoi : indiquez le motif de cessation.");
            }
            if (etat != EtatDeLElement.CESSE && motif.isPresent()) {
                throw new RegleMetierViolee("refus.domaine.plan.seul-element-cesse-porte-motif-cessation",
                        "Seul un élément cessé porte un motif de cessation.");
            }
            if (etat == EtatDeLElement.ATTEINT && resultats.atteint().isEmpty()) {
                throw new RegleMetierViolee("refus.domaine.plan.objectif-atteint-dit-ete-atteint-indiquez",
                        "Un objectif atteint dit ce qui a été atteint : indiquez le résultat atteint.");
            }
        }
    }

    public ElementDuPlan {
        if (cle == null || intention == null || suivi == null) {
            throw new RegleMetierViolee("refus.domaine.plan.element-plan-porte-cle-intention-suivi",
                    "Un élément du plan porte une clé, une intention et un suivi.");
        }
        responsables = List.copyOf(Objects.requireNonNullElse(responsables, List.of()));
        if (responsables.size() > RESPONSABLES_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.plan.element-nomme-plus-responsables",
                    "Un élément nomme au plus {{responsablesMaximum}} responsables.",
                    ParametreDeRefus.texte("responsablesMaximum", String.valueOf(RESPONSABLES_MAXIMUM)));
        }
        exigerSansDoublon(responsables);
    }

    private static void exigerSansDoublon(List<Responsable> responsables) {
        List<Responsable> vus = new ArrayList<>();
        for (Responsable responsable : responsables) {
            if (vus.stream().anyMatch(responsable::designeLeMeme)) {
                throw new RegleMetierViolee("refus.domaine.plan.nomme-deux-fois-meme-element",
                        "« {{responsable}} » est nommé deux fois pour le même élément.",
                        ParametreDeRefus.texte("responsable", String.valueOf(responsable.libelle())));
            }
            vus.add(responsable);
        }
    }

    public EtatDeLElement etat() {
        return suivi.etat();
    }

    public String objectif() {
        return intention.objectif();
    }

    /** Vrai si un partenaire hors de l'établissement porte cet élément. */
    public boolean engageUnPartenaire() {
        return responsables.stream().anyMatch(responsable -> responsable.nature() == Responsable.Nature.PARTENAIRE);
    }

    /**
     * Vrai si l'élément, encore actif, est porté par ce compte (critère 5.12) : un élément atteint ou cessé
     * dit qui le portait alors, et un transfert de charge n'a pas à le réécrire.
     */
    public boolean estConfieA(String compte) {
        return suivi.etat() == EtatDeLElement.ACTIF && responsables.stream().anyMatch(responsable ->
                responsable.nature() == Responsable.Nature.INTERVENANT && responsable.reference().equals(compte));
    }

    /**
     * Le même élément, porté par l'intervenant qui reçoit à la place de celui qui part (critère 5.12, ADR-0058);
     * s'il le nommait déjà, celui qui part se retire simplement. Un élément qui n'est pas confié à celui qui part
     * reste tel quel.
     */
    public ElementDuPlan confier(String sortant, Responsable entrant) {
        if (!estConfieA(sortant)) {
            return this;
        }
        boolean entrantDejaNomme = responsables.stream().anyMatch(entrant::designeLeMeme);
        List<Responsable> confies = new ArrayList<>();
        for (Responsable responsable : responsables) {
            boolean estLeSortant = responsable.nature() == Responsable.Nature.INTERVENANT
                    && responsable.reference().equals(sortant);
            if (!estLeSortant) {
                confies.add(responsable);
            } else if (!entrantDejaNomme) {
                confies.add(entrant);
            }
        }
        return new ElementDuPlan(cle, intention, confies, suivi);
    }

    /**
     * Les champs qui diffèrent de la version antérieure de cet élément, en clair, dans l'ordre où le
     * plan les présente.
     */
    public List<EcartDeChamp> ecartsDepuis(ElementDuPlan anterieur) {
        List<EcartDeChamp> ecarts = new ArrayList<>();
        Intention avant = anterieur.intention;
        Suivi suiviAvant = anterieur.suivi;
        comparer(ecarts, EcartDeChamp.PROBLEMATIQUE, avant.problematique(), intention.problematique());
        comparer(ecarts, EcartDeChamp.PROBLEME_DE_SANTE, texte(avant.problemeDeSante()),
                texte(intention.problemeDeSante()));
        comparer(ecarts, EcartDeChamp.OBJECTIF, avant.objectif(), intention.objectif());
        comparer(ecarts, EcartDeChamp.MOYENS, avant.moyens(), intention.moyens());
        comparer(ecarts, EcartDeChamp.RESPONSABLES, enClair(anterieur.responsables), enClair(responsables));
        comparer(ecarts, EcartDeChamp.ECHEANCE, texte(suiviAvant.echeance()), texte(suivi.echeance()));
        comparer(ecarts, EcartDeChamp.RESULTAT_ATTENDU, suiviAvant.resultats().attendu().orElse(null),
                suivi.resultats().attendu().orElse(null));
        comparer(ecarts, EcartDeChamp.RESULTAT_ATTEINT, suiviAvant.resultats().atteint().orElse(null),
                suivi.resultats().atteint().orElse(null));
        comparer(ecarts, EcartDeChamp.ETAT, suiviAvant.etat().enClair(), suivi.etat().enClair());
        comparer(ecarts, EcartDeChamp.MOTIF_DE_CESSATION, suiviAvant.motifDeCessation().orElse(null),
                suivi.motifDeCessation().orElse(null));
        return List.copyOf(ecarts);
    }

    private static void comparer(List<EcartDeChamp> ecarts, String champ, String avant, String apres) {
        if (!Objects.equals(avant, apres)) {
            ecarts.add(new EcartDeChamp(champ, avant, apres));
        }
    }

    private static String texte(Optional<?> valeur) {
        return valeur.map(Object::toString).orElse(null);
    }

    private static String enClair(List<Responsable> responsables) {
        return responsables.isEmpty() ? null
                : responsables.stream().map(Responsable::enClair).collect(Collectors.joining("; "));
    }
}
