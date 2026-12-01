package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Une version d'un plan d'intervention : le plan entier tel qu'il a été arrêté, sa date d'entrée en
 * vigueur, son auteur et l'instant de l'enregistrement (critères 4.2 et 4.11 du Devis).
 *
 * <p>Une version n'est jamais modifiée : réviser un plan, c'est en ajouter une (ADR-0018, ADR-0030).
 * Chacune porte le contenu complet plutôt qu'un différentiel, pour que la version en vigueur à une date
 * se lise sans rejouer l'historique, et que deux versions quelconques se comparent directement.
 *
 * @param motif     raison de la révision, exigée à partir de la deuxième version
 * @param registres le gabarit cité et les inscriptions en registre (ADR-0142); aucun pour un plan sans gabarit
 */
public record VersionDuPlan(int numero, Enregistrement enregistrement, Optional<String> motif,
                            List<ElementDuPlan> elements, RegistresDeLaVersion registres) {

    static final int ELEMENTS_MAXIMUM = 50;

    /** Qui a arrêté la version, quand elle a été enregistrée, et à compter de quand elle s'applique. */
    public record Enregistrement(LocalDate enVigueurLe, String auteur, Instant enregistreeA) {

        public Enregistrement {
            if (enVigueurLe == null) {
                throw new RegleMetierViolee("refus.domaine.plan.indiquez-date-entree-vigueur-version",
                        "Indiquez la date d'entrée en vigueur de la version.");
            }
            auteur = TexteDuPlan.exiger(auteur, "L'auteur de la version", 128);
            Objects.requireNonNull(enregistreeA, "instant d'enregistrement");
        }
    }

    public VersionDuPlan {
        if (numero < 1) {
            throw new RegleMetierViolee("refus.domaine.plan.versions-plan-numerotent-partir-1",
                    "Les versions d'un plan se numérotent à partir de 1.");
        }
        Objects.requireNonNull(enregistrement, "enregistrement");
        motif = TexteDuPlan.facultatif(motif, "Le motif de la révision", 500);
        if (numero > 1 && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.revision-dit-pourquoi-plan-change-indiquez-motif",
                    "Une révision dit pourquoi le plan change : indiquez le motif.");
        }
        elements = List.copyOf(Objects.requireNonNullElse(elements, List.of()));
        registres = Objects.requireNonNullElse(registres, RegistresDeLaVersion.AUCUN);
        exigerDesElements(elements, registres);
    }

    /** Une version sans gabarit : ses seuls éléments, comme avant ADR-0142. */
    public VersionDuPlan(int numero, Enregistrement enregistrement, Optional<String> motif,
                         List<ElementDuPlan> elements) {
        this(numero, enregistrement, motif, elements, RegistresDeLaVersion.AUCUN);
    }

    private static void exigerDesElements(List<ElementDuPlan> elements, RegistresDeLaVersion registres) {
        if (elements.isEmpty() && registres.entrees().isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.plan-porte-moins-problematique-avec-son-objectif",
                    "Un plan porte au moins une problématique, avec son objectif et ses moyens.");
        }
        if (elements.size() > ELEMENTS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.plan.plan-porte-plus-elements",
                    "Un plan porte au plus {{elementsMaximum}} éléments.",
                    ParametreDeRefus.texte("elementsMaximum", String.valueOf(ELEMENTS_MAXIMUM)));
        }
        Set<UUID> cles = new HashSet<>();
        for (ElementDuPlan element : elements) {
            if (!cles.add(element.cle())) {
                throw new RegleMetierViolee("refus.domaine.plan.meme-element-figure-deux-fois-version",
                        "Un même élément figure deux fois dans la version.");
            }
        }
    }

    public LocalDate enVigueurLe() {
        return enregistrement.enVigueurLe();
    }

    public String auteur() {
        return enregistrement.auteur();
    }

    public Instant enregistreeA() {
        return enregistrement.enregistreeA();
    }

    /** L'élément de cette clé dans cette version, s'il y figure. */
    public Optional<ElementDuPlan> element(UUID cle) {
        return elements.stream().filter(element -> element.cle().equals(cle)).findFirst();
    }

    /** Nombre d'éléments dans cet état. */
    public long compte(EtatDeLElement etat) {
        return elements.stream().filter(element -> element.etat() == etat).count();
    }
}
