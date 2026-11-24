package ca.vinaitsolution.telesoin.domain.plateforme;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

/**
 * Devis 16.12 (ADR-0086) — la nature d'un environnement : celle que déclare une instance, et celle dont une base
 * porte l'empreinte.
 *
 * <p>Le vocabulaire est celui du bandeau d'environnement de l'interface ({@code TELESOIN_ENVIRONNEMENT}), qui nomme
 * le test « recette » : les deux mots désignent la même nature.
 */
public enum NatureDEnvironnement {
    PRODUCTION("production"),
    TEST("test"),
    FORMATION("formation"),
    DEVELOPPEMENT("développement");

    private static final Map<String, NatureDEnvironnement> DECLARATIONS = Map.of(
            "production", PRODUCTION,
            "test", TEST,
            "recette", TEST,
            "formation", FORMATION,
            "developpement", DEVELOPPEMENT);

    private final String libelle;

    NatureDEnvironnement(String libelle) {
        this.libelle = libelle;
    }

    /**
     * La nature déclarée par la configuration d'une instance, casse et accents ignorés.
     *
     * @throws NatureDEnvironnementInconnue si la valeur ne désigne aucune nature — une faute de frappe ne fait jamais
     *                                      démarrer une instance sous une nature qu'elle n'a pas déclarée
     */
    public static NatureDEnvironnement declaree(String valeur) {
        String normalisee = valeur == null ? "" : Normalizer.normalize(valeur.strip(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
        NatureDEnvironnement nature = DECLARATIONS.get(normalisee);
        if (nature == null) {
            throw new NatureDEnvironnementInconnue(valeur);
        }
        return nature;
    }

    public boolean estProduction() {
        return this == PRODUCTION;
    }

    /** Le nom de la nature, tel qu'un message le dit. */
    public String libelle() {
        return libelle;
    }
}
