package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Clé d'un module du catalogue (ex. {@code telesurveillance}).
 *
 * <p>Minuscules, chiffres et tirets : elle sert de clé dans les tables d'activation par tenant et
 * dans les clés de libellés. Une clé libre (espaces, accents) se recopierait partout avant qu'on ne
 * s'en aperçoive.
 */
public record CleDeModule(String valeur) implements Comparable<CleDeModule> {

    private static final Pattern FORME = Pattern.compile("[a-z][a-z0-9-]{1,40}");

    public CleDeModule {
        if (valeur == null || !FORME.matcher(valeur).matches()) {
            throw new RegleMetierViolee("refus.domaine.plateforme.cle-module-invalide-attendu-minuscules-chiffres-tirets",
                    "Clé de module invalide : « {{valeur}} ». Attendu : minuscules, chiffres et tirets, de 2 à 41 caractères.",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    @Override
    public int compareTo(CleDeModule autre) {
        return valeur.compareTo(autre.valeur);
    }

    @Override
    public String toString() {
        return valeur;
    }
}
