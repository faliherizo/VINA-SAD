package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Les libellés livrés de l'interface, par langue : la référence que l'établissement surcharge et à
 * laquelle il revient (critère 1.2, ADR-0087).
 *
 * <p>Constitué au démarrage depuis les fichiers {@code i18n} : un fichier incohérent — une langue sans
 * le français, une clé qu'une autre langue déclare et que le français ignore, des paramètres qui
 * diffèrent d'une langue à l'autre — empêche le démarrage plutôt que de se découvrir à l'écran.
 *
 * <p>Une clé que le français déclare et qu'une autre langue n'a pas encore traduite y vaut sa valeur
 * française (ADR-0108) : l'écran passé aux clés s'affiche, en anglais, avec ses libellés traduits et
 * le reste en français, plutôt que de refuser de démarrer ou d'afficher une clé.
 */
public final class CatalogueDesLibelles {

    private final SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres;
    /** Les seules valeurs que chaque fichier déclare, sans le repli sur le français. */
    private final Map<LangueDeLibelle, Map<CleDeLibelle, String>> traduites;
    private final SortedSet<CleDeLibelle> cles;

    private CatalogueDesLibelles(SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres,
                                 Map<LangueDeLibelle, Map<CleDeLibelle, String>> traduites,
                                 SortedSet<CleDeLibelle> cles) {
        this.livres = livres;
        this.traduites = traduites;
        this.cles = cles;
    }

    /**
     * @throws LibelleInvalide si le français manque, si une langue déclare une clé inconnue du français, ou
     *                         si une traduction n'a pas les paramètres du français
     */
    public static CatalogueDesLibelles constituer(Map<LangueDeLibelle, Map<CleDeLibelle, String>> parLangue) {
        if (parLangue == null || !parLangue.containsKey(LangueDeLibelle.FRANCAIS)) {
            throw new LibelleInvalide("refus.domaine.libelle.libelles-interface-livres-moins-francais",
                    "Les libellés de l'interface sont livrés au moins en français.");
        }
        SortedMap<CleDeLibelle, String> reference = new TreeMap<>(parLangue.get(LangueDeLibelle.FRANCAIS));
        SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres = new TreeMap<>();
        Map<LangueDeLibelle, Map<CleDeLibelle, String>> traduites = new TreeMap<>();
        parLangue.forEach((langue, valeurs) -> {
            exigerConcordance(reference, langue, valeurs);
            SortedMap<CleDeLibelle, String> completees = new TreeMap<>(reference);
            completees.putAll(valeurs);
            livres.put(langue, Collections.unmodifiableSortedMap(completees));
            traduites.put(langue, Map.copyOf(valeurs));
        });
        return new CatalogueDesLibelles(Collections.unmodifiableSortedMap(livres),
                Collections.unmodifiableMap(traduites),
                Collections.unmodifiableSortedSet(new TreeSet<>(reference.keySet())));
    }

    private static void exigerConcordance(SortedMap<CleDeLibelle, String> reference, LangueDeLibelle langue,
                                          Map<CleDeLibelle, String> valeurs) {
        if (!reference.keySet().containsAll(valeurs.keySet())) {
            throw new LibelleInvalide("refus.domaine.libelle.libelles-livres-declarent-cle-francais-declare",
                    "Les libellés livrés en « {{langue}} » déclarent une clé que le français ne déclare pas.",
                    ParametreDeRefus.texte("langue", String.valueOf(langue)));
        }
        valeurs.forEach((cle, valeur) -> {
            if (!ParametresDInterpolation.de(valeur).equals(ParametresDInterpolation.de(reference.get(cle)))) {
                throw new LibelleInvalide("refus.domaine.libelle.libelle-livre-parametres-francais",
                        "Le libellé livré « {{cle}} » en « {{langue}} » n'a pas les paramètres du français.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle)),
                        ParametreDeRefus.texte("langue", String.valueOf(langue)));
            }
        });
    }

    public SortedSet<LangueDeLibelle> langues() {
        return Collections.unmodifiableSortedSet(new TreeSet<>(livres.keySet()));
    }

    public SortedSet<CleDeLibelle> cles() {
        return cles;
    }

    /** La valeur livrée d'une clé connue dans une langue offerte. */
    public String livre(CleDeLibelle cle, LangueDeLibelle langue) {
        return exigerLangue(langue).get(exigerCle(cle));
    }

    /**
     * La valeur qu'un fichier déclare pour cette clé dans cette langue, sans repli sur le français : vide pour
     * une clé inconnue, une langue non livrée ou une clé que la langue ne traduit pas encore (ADR-0123).
     */
    public Optional<String> traduction(CleDeLibelle cle, LangueDeLibelle langue) {
        return Optional.ofNullable(traduites.getOrDefault(langue, Map.of()).get(cle));
    }

    /** Toutes les valeurs livrées d'une langue offerte, par clé. */
    public SortedMap<CleDeLibelle, String> livres(LangueDeLibelle langue) {
        return exigerLangue(langue);
    }

    /** @throws LibelleInvalide si aucun libellé livré ne porte cette clé : on ne surcharge que l'existant */
    public CleDeLibelle exigerCle(CleDeLibelle cle) {
        if (!cles.contains(cle)) {
            throw new LibelleInvalide("refus.domaine.libelle.libelle-interface-porte-cle",
                    "Aucun libellé de l'interface ne porte la clé « {{cle}} ».",
                    ParametreDeRefus.texte("cle", String.valueOf(cle)));
        }
        return cle;
    }

    private SortedMap<CleDeLibelle, String> exigerLangue(LangueDeLibelle langue) {
        SortedMap<CleDeLibelle, String> valeurs = livres.get(langue);
        if (valeurs == null) {
            throw new LibelleInvalide("refus.domaine.libelle.libelles-interface-livres-langues",
                    "Les libellés de l'interface ne sont pas livrés en « {{langue}} » (langues : {{livres}}).",
                    ParametreDeRefus.texte("langue", String.valueOf(langue)),
                    ParametreDeRefus.texte("livres", String.valueOf(livres.keySet())));
        }
        return valeurs;
    }
}
