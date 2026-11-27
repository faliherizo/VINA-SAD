package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Ce qu'une version de plan doit à son gabarit (ADR-0142) : la version du gabarit qui l'a structurée, et ses
 * inscriptions en registre. Un plan sans gabarit n'en a aucune : il reste fait de ses seuls éléments, comme avant.
 *
 * @param gabarit la version du gabarit selon laquelle la version du plan a été vérifiée, s'il y en a une
 */
public record RegistresDeLaVersion(Optional<ReferenceDeGabarit> gabarit, List<EntreeDeRegistre> entrees) {

    /** Sans gabarit ni inscription. */
    public static final RegistresDeLaVersion AUCUN = new RegistresDeLaVersion(Optional.empty(), List.of());

    static final int INSCRIPTIONS_MAXIMUM = 200;

    public RegistresDeLaVersion {
        gabarit = Objects.requireNonNullElse(gabarit, Optional.empty());
        entrees = List.copyOf(Objects.requireNonNullElse(entrees, List.of()));
        if (gabarit.isEmpty() && !entrees.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.plan.inscriptions-sans-gabarit",
                    "Ce plan ne suit aucun gabarit : il n'a pas de rubrique où inscrire.");
        }
        if (entrees.size() > INSCRIPTIONS_MAXIMUM) {
            throw new RegleMetierViolee("refus.domaine.plan.inscriptions-au-plus",
                    "Une version de plan porte au plus {{maximum}} inscriptions.",
                    ParametreDeRefus.nombre("maximum", INSCRIPTIONS_MAXIMUM));
        }
        exigerDesInscriptionsDistinctes(entrees);
    }

    private static void exigerDesInscriptionsDistinctes(List<EntreeDeRegistre> entrees) {
        Set<UUID> cles = new HashSet<>();
        Set<String> numeros = new HashSet<>();
        for (EntreeDeRegistre entree : entrees) {
            if (!cles.add(entree.cle()) || !numeros.add(entree.section() + "#" + entree.numero())) {
                throw new RegleMetierViolee("refus.domaine.plan.inscription-figure-deux-fois",
                        "L'inscription {{numero}} de la rubrique « {{section}} » figure deux fois dans la version.",
                        ParametreDeRefus.nombre("numero", entree.numero()),
                        ParametreDeRefus.texte("section", entree.section()));
            }
        }
    }

    /** L'inscription de cette clé, si elle figure dans la version. */
    public Optional<EntreeDeRegistre> entree(UUID cle) {
        return entrees.stream().filter(entree -> entree.cle().equals(cle)).findFirst();
    }

    /** Le plus grand numéro inscrit dans cette rubrique, 0 si elle est vide. */
    public int dernierNumero(String section) {
        return entrees.stream().filter(entree -> entree.section().equals(section))
                .mapToInt(EntreeDeRegistre::numero).max().orElse(0);
    }
}
