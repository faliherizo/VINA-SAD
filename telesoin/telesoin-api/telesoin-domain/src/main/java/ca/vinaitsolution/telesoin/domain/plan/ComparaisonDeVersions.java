package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Ce qui a changé d'une version d'un plan à une version plus récente (critère 4.11 du Devis) :
 * éléments ajoutés, modifiés, atteints, cessés, et la date d'entrée en vigueur.
 *
 * <p>La nature de chaque changement est dite par un mot — « ajouté », « modifié », « atteint »,
 * « cessé » — et non par une couleur : l'écran la répète en texte (WCAG 2.2, critère 1.4.1).
 * Les éléments inchangés n'y figurent pas.
 */
public record ComparaisonDeVersions(VersionDuPlan de, VersionDuPlan a, List<Changement> changements) {

    /** Sorte de changement d'un élément entre deux versions. */
    public enum Nature {
        AJOUTE("Ajouté"),
        MODIFIE("Modifié"),
        ATTEINT("Atteint"),
        CESSE("Cessé");

        private final String enClair;

        Nature(String enClair) {
            this.enClair = enClair;
        }

        public String enClair() {
            return enClair;
        }
    }

    /**
     * Le changement d'un élément, avec les champs qui diffèrent; un élément ajouté n'en liste aucun,
     * tout y est nouveau.
     */
    public record Changement(UUID element, Nature nature, String objectif, List<EcartDeChamp> ecarts) {

        public Changement {
            ecarts = List.copyOf(ecarts);
        }
    }

    public ComparaisonDeVersions {
        changements = List.copyOf(changements);
    }

    /** Compare une version à une version plus récente du même plan. */
    public static ComparaisonDeVersions entre(VersionDuPlan de, VersionDuPlan a) {
        if (de.numero() >= a.numero()) {
            throw new RegleMetierViolee("refus.domaine.plan.comparez-version-version-plus-recente-meme-plan",
                    "Comparez une version à une version plus récente du même plan.");
        }
        List<Changement> changements = new ArrayList<>();
        for (ElementDuPlan element : a.elements()) {
            changement(de.element(element.cle()), element).ifPresent(changements::add);
        }
        return new ComparaisonDeVersions(de, a, changements);
    }

    private static Optional<Changement> changement(Optional<ElementDuPlan> anterieur, ElementDuPlan element) {
        if (anterieur.isEmpty()) {
            return Optional.of(new Changement(element.cle(), Nature.AJOUTE, element.objectif(), List.of()));
        }
        List<EcartDeChamp> ecarts = element.ecartsDepuis(anterieur.get());
        if (ecarts.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new Changement(element.cle(), nature(anterieur.get().etat(), element.etat()),
                element.objectif(), ecarts));
    }

    private static Nature nature(EtatDeLElement avant, EtatDeLElement apres) {
        if (avant != apres && apres == EtatDeLElement.CESSE) {
            return Nature.CESSE;
        }
        if (avant != apres && apres == EtatDeLElement.ATTEINT) {
            return Nature.ATTEINT;
        }
        return Nature.MODIFIE;
    }

    /** Vrai si la date d'entrée en vigueur diffère entre les deux versions. */
    public boolean dateDEntreeEnVigueurChangee() {
        return !de.enVigueurLe().equals(a.enVigueurLe());
    }

    /** Vrai si rien ne distingue les deux versions, ni contenu ni date d'entrée en vigueur. */
    public boolean estSansChangement() {
        return changements.isEmpty() && !dateDEntreeEnVigueurChangee();
    }

    /** Nombre de changements de cette nature. */
    public long compte(Nature nature) {
        return changements.stream().filter(changement -> changement.nature() == nature).count();
    }
}
