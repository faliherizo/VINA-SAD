package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Règle d'applicabilité d'un outil clinique (critère 4.9 du Devis, ADR-0032) : à quelles
 * professions, quels rôles, services, programmes, territoires et contextes d'intervention le
 * formulaire est destiné.
 *
 * <p>Déclarative, par dimension, en codes stables (codes de valeur de référentiel, codes de
 * territoire, codes de rôle). Une dimension vide ne restreint rien; une dimension renseignée exige
 * que la situation de saisie porte au moins une des valeurs nommées. Une valeur que la situation
 * <strong>ignore</strong> — un usager sans territoire, une intervenante sans profession déclarée —
 * ne satisfait pas une dimension restreinte : l'outil n'est pas proposé, faute de pouvoir dire qu'il
 * s'applique.
 *
 * <p>C'est une règle de <strong>pertinence</strong>, non d'autorisation : le droit de remplir reste
 * la permission {@code questionnaires.formulaires.remplir}. Elle est néanmoins revérifiée par le
 * serveur à l'ouverture et à l'enregistrement, pour qu'un outil hors de son champ ne se remplisse
 * pas en devinant son code.
 */
public record Applicabilite(Set<String> professions, Set<String> roles, Set<String> services,
                           Set<String> programmes, Set<String> territoires, Set<String> contextes) {

    public static final Applicabilite UNIVERSELLE =
            new Applicabilite(Set.of(), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

    private static final int VALEURS_PAR_DIMENSION = 50;

    public Applicabilite {
        professions = codes(professions, "professions");
        roles = codes(roles, "rôles");
        services = codes(services, "services");
        programmes = codes(programmes, "programmes");
        territoires = codes(territoires, "territoires");
        contextes = codes(contextes, "contextes d'intervention");
    }

    public boolean estUniverselle() {
        return equals(UNIVERSELLE);
    }

    /** L'outil s'applique-t-il à cette situation ? */
    public boolean estApplicableA(SituationDeSaisie situation) {
        return motifsDeNonApplicabilite(situation).isEmpty();
    }

    /** Dimensions que la situation ne satisfait pas — ce que l'écran explique à qui s'étonne. */
    public List<String> motifsDeNonApplicabilite(SituationDeSaisie situation) {
        List<String> motifs = new ArrayList<>();
        retenir(motifs, "profession", professions, situation.profession().map(Set::of).orElse(Set.of()));
        retenir(motifs, "rôle", roles, situation.roles());
        retenir(motifs, "service", services, situation.services());
        retenir(motifs, "programme", programmes, situation.programmes());
        retenir(motifs, "territoire", territoires, situation.territoire().map(Set::of).orElse(Set.of()));
        retenir(motifs, "contexte d'intervention", contextes,
                situation.contexte().map(Set::of).orElse(Set.of()));
        return List.copyOf(motifs);
    }

    /** Les dimensions renseignées, par nom — pour l'affichage et la persistance. */
    public Map<String, Set<String>> dimensions() {
        Map<String, Set<String>> dimensions = new LinkedHashMap<>();
        dimensions.put("professions", professions);
        dimensions.put("roles", roles);
        dimensions.put("services", services);
        dimensions.put("programmes", programmes);
        dimensions.put("territoires", territoires);
        dimensions.put("contextes", contextes);
        return dimensions;
    }

    private static void retenir(List<String> motifs, String dimension, Set<String> attendues, Set<String> portees) {
        if (attendues.isEmpty() || portees.stream().anyMatch(attendues::contains)) {
            return;
        }
        motifs.add("%s hors de : %s".formatted(dimension, String.join(", ", attendues)));
    }

    private static Set<String> codes(Set<String> valeurs, String dimension) {
        if (valeurs == null) {
            return Set.of();
        }
        Set<String> retenues = new TreeSet<>();
        for (String valeur : valeurs) {
            Optional.ofNullable(valeur).map(String::trim).filter(code -> !code.isEmpty()).ifPresent(code -> {
                if (code.length() > 64) {
                    throw new RegleMetierViolee("refus.domaine.questionnaire.code-applicabilite-tient-64-caracteres",
                            "Un code d'applicabilité tient en 64 caractères : {{code}}",
                            ParametreDeRefus.texte("code", String.valueOf(code)));
                }
                retenues.add(code);
            });
        }
        if (retenues.size() > VALEURS_PAR_DIMENSION) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.regle-applicabilite-nomme-plus",
                    "Une règle d'applicabilité nomme au plus {{valeursParDimension}} {{dimension}}.",
                    ParametreDeRefus.texte("valeursParDimension", String.valueOf(VALEURS_PAR_DIMENSION)),
                    ParametreDeRefus.texte("dimension", String.valueOf(dimension)));
        }
        return Set.copyOf(retenues);
    }
}
