package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Une inscription dans une rubrique en registre d'un plan (ADR-0142) : un constat d'évaluation, une directive
 * infirmière, une révision prévue. Elle est numérotée dans sa rubrique, datée et paraphée; elle se clôt — résolue,
 * satisfaite, cessée — par une date et un paraphe, sans s'effacer ni se réécrire : la modifier, c'est la clore et en
 * inscrire une autre.
 *
 * <p>La {@code cle} est stable d'une version du plan à l'autre, comme celle d'un élément.
 *
 * @param valeurs les champs remplis, par code; un champ vide n'y figure pas
 * @param cloture la date et le paraphe de la clôture, si l'inscription est close
 */
public record EntreeDeRegistre(UUID cle, String section, int numero, Visa inscription, Map<String, String> valeurs,
                               Optional<Visa> cloture) {

    static final int VALEUR_MAXIMALE = 1000;

    /** Une date et un paraphe : qui a inscrit ou clos, et quand. */
    public record Visa(LocalDate le, String initiales) {

        private static final Pattern INITIALES = Pattern.compile("[\\p{L}.'-]{1,8}");

        public Visa {
            initiales = initiales == null ? "" : initiales.strip();
            if (le == null || !INITIALES.matcher(initiales).matches()) {
                throw new RegleMetierViolee("refus.domaine.plan.visa-date-initiales",
                        "Une inscription se date et se paraphe : une date et des initiales de 1 à 8 lettres.");
            }
        }
    }

    public EntreeDeRegistre {
        if (cle == null || inscription == null) {
            throw new RegleMetierViolee("refus.domaine.plan.inscription-porte-cle-visa",
                    "Une inscription porte sa clé, sa date et ses initiales.");
        }
        section = CodeDeGabarit.exiger(section);
        if (numero < 1) {
            throw new RegleMetierViolee("refus.domaine.plan.inscriptions-numerotent-partir-1",
                    "Les inscriptions d'une rubrique se numérotent à partir de 1.");
        }
        valeurs = nettoyer(valeurs);
        cloture = Objects.requireNonNullElse(cloture, Optional.empty());
        if (cloture.filter(close -> close.le().isBefore(inscription.le())).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.plan.cloture-precede-inscription",
                    "L'inscription {{numero}} ne se clôt pas avant d'avoir été inscrite.",
                    ParametreDeRefus.nombre("numero", numero));
        }
    }

    private static Map<String, String> nettoyer(Map<String, String> valeurs) {
        Map<String, String> retenues = new HashMap<>();
        Objects.requireNonNullElse(valeurs, Map.<String, String>of()).forEach((champ, valeur) ->
                TexteDuPlan.facultatif(valeur, "« %s »".formatted(champ), VALEUR_MAXIMALE)
                        .ifPresent(texte -> retenues.put(champ, texte)));
        return Map.copyOf(retenues);
    }

    public boolean estClose() {
        return cloture.isPresent();
    }

    /**
     * Vrai si cette inscription prolonge fidèlement l'inscription antérieure de même clé : même rubrique, même
     * numéro, même visa, mêmes valeurs, et la clôture antérieure, s'il y en avait une, conservée telle quelle.
     */
    public boolean prolonge(EntreeDeRegistre anterieure) {
        boolean memeInscription = section.equals(anterieure.section) && numero == anterieure.numero
                && inscription.equals(anterieure.inscription) && valeurs.equals(anterieure.valeurs);
        return memeInscription && (anterieure.cloture.isEmpty() || anterieure.cloture.equals(cloture));
    }
}
