package ca.vinaitsolution.telesoin.domain.libelle;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Une phrase que le serveur compose de données — « Résolution — {{probleme}} » —, gardée avec sa clé et ses
 * paramètres pour être rendue dans la langue du lecteur (critère 1.2, ADR-0123, extension du 2026-12-01).
 *
 * <p>Le gabarit français est celui du code : {@link #enFrancais()} rend, mot pour mot, la phrase qu'on composait
 * avant. Une traduction est un autre gabarit de mêmes paramètres {@code {{nom}}}, que {@link #selon(String)}
 * remplit des mêmes valeurs — les données ne se traduisent pas, seule la phrase qui les entoure.
 */
public record PhraseRedigee(CleDeLibelle cle, String gabarit, Map<String, String> parametres) {

    private static final Pattern PARAMETRE = Pattern.compile("\\{\\{\\s*([A-Za-z]\\w*)\\s*}}");

    public PhraseRedigee {
        Objects.requireNonNull(cle, "cle");
        Objects.requireNonNull(gabarit, "gabarit");
        parametres = Map.copyOf(parametres);
    }

    /** Une phrase d'un seul paramètre, la forme la plus courante. */
    public static PhraseRedigee de(String cle, String gabarit, String parametre, String valeur) {
        return new PhraseRedigee(new CleDeLibelle(cle), gabarit, Map.of(parametre, valeur));
    }

    public String enFrancais() {
        return selon(gabarit);
    }

    /** Le gabarit donné, ses paramètres remplis; un paramètre que la phrase ne porte pas reste écrit tel quel. */
    public String selon(String gabaritTraduit) {
        Matcher trouve = PARAMETRE.matcher(gabaritTraduit);
        return trouve.replaceAll(parametre -> Matcher.quoteReplacement(
                parametres.getOrDefault(parametre.group(1), parametre.group())));
    }
}
