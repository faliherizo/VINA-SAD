package ca.vinaitsolution.telesoin.domain.libelle;

import java.util.Collections;
import java.util.Map;
import java.util.SortedMap;
import java.util.SortedSet;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Les libellés livrés de l'interface, par langue : la référence que l'établissement surcharge et à
 * laquelle il revient (critère 1.2, ADR-0087).
 *
 * <p>Constitué au démarrage depuis les fichiers {@code i18n} : un fichier incohérent — une langue sans
 * le français, une clé présente dans une langue et absente de l'autre, des paramètres qui diffèrent
 * d'une langue à l'autre — empêche le démarrage plutôt que de se découvrir à l'écran.
 */
public final class CatalogueDesLibelles {

    private final SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres;
    private final SortedSet<CleDeLibelle> cles;

    private CatalogueDesLibelles(SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres,
                                 SortedSet<CleDeLibelle> cles) {
        this.livres = livres;
        this.cles = cles;
    }

    /**
     * @throws LibelleInvalide si le français manque, ou si les langues ne déclarent pas les mêmes clés
     *                         avec les mêmes paramètres
     */
    public static CatalogueDesLibelles constituer(Map<LangueDeLibelle, Map<CleDeLibelle, String>> parLangue) {
        if (parLangue == null || !parLangue.containsKey(LangueDeLibelle.FRANCAIS)) {
            throw new LibelleInvalide("Les libellés de l'interface sont livrés au moins en français.");
        }
        SortedMap<LangueDeLibelle, SortedMap<CleDeLibelle, String>> livres = new TreeMap<>();
        parLangue.forEach((langue, valeurs) -> livres.put(langue, Collections.unmodifiableSortedMap(new TreeMap<>(valeurs))));
        SortedMap<CleDeLibelle, String> reference = livres.get(LangueDeLibelle.FRANCAIS);
        livres.forEach((langue, valeurs) -> exigerConcordance(reference, langue, valeurs));
        return new CatalogueDesLibelles(Collections.unmodifiableSortedMap(livres),
                Collections.unmodifiableSortedSet(new TreeSet<>(reference.keySet())));
    }

    private static void exigerConcordance(SortedMap<CleDeLibelle, String> reference, LangueDeLibelle langue,
                                          SortedMap<CleDeLibelle, String> valeurs) {
        if (!valeurs.keySet().equals(reference.keySet())) {
            throw new LibelleInvalide("Les libellés livrés en « %s » ne déclarent pas les mêmes clés qu'en français."
                    .formatted(langue));
        }
        valeurs.forEach((cle, valeur) -> {
            if (!ParametresDInterpolation.de(valeur).equals(ParametresDInterpolation.de(reference.get(cle)))) {
                throw new LibelleInvalide("Le libellé livré « %s » en « %s » n'a pas les paramètres du français."
                        .formatted(cle, langue));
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

    /** Toutes les valeurs livrées d'une langue offerte, par clé. */
    public SortedMap<CleDeLibelle, String> livres(LangueDeLibelle langue) {
        return exigerLangue(langue);
    }

    /** @throws LibelleInvalide si aucun libellé livré ne porte cette clé : on ne surcharge que l'existant */
    public CleDeLibelle exigerCle(CleDeLibelle cle) {
        if (!cles.contains(cle)) {
            throw new LibelleInvalide("Aucun libellé de l'interface ne porte la clé « %s ».".formatted(cle));
        }
        return cle;
    }

    private SortedMap<CleDeLibelle, String> exigerLangue(LangueDeLibelle langue) {
        SortedMap<CleDeLibelle, String> valeurs = livres.get(langue);
        if (valeurs == null) {
            throw new LibelleInvalide("Les libellés de l'interface ne sont pas livrés en « %s » (langues : %s)."
                    .formatted(langue, livres.keySet()));
        }
        return valeurs;
    }
}
