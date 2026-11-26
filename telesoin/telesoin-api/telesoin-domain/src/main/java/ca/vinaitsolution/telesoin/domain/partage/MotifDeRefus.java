package ca.vinaitsolution.telesoin.domain.partage;

import java.io.Serializable;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Ce qu'un refus du domaine dit, sous une forme traduisible (critère 1.2, ADR-0123) : une clé du fichier
 * {@code i18n/refus_<langue>.properties}, le gabarit français et les données qu'il cite.
 *
 * <p>Le domaine ne connaît aucune autre langue, ni aucun cadre : il rédige le français, comme avant, et la
 * frontière web traduit par la clé quand la requête demande une autre langue. Le gabarit français est
 * celui du fichier de référence, mot pour mot ({@code RefusDuDomaineArchitectureTest}).
 *
 * @param cle        la clé de traduction, {@code refus.<couche>.<module>.<sujet>}
 * @param gabarit    le texte français, ses paramètres écrits {@code {{nom}}}
 * @param parametres les données citées, une par paramètre du gabarit
 */
public record MotifDeRefus(String cle, String gabarit, List<ParametreDeRefus> parametres) implements Serializable {

    private static final Pattern FORME_DE_CLE = Pattern.compile("refus(\\.[a-z0-9][a-z0-9-]*){2,}");
    private static final int LONGUEUR_MAXIMALE_DE_CLE = 160;
    private static final Pattern PARAMETRE = Pattern.compile("\\{\\{\\s*([A-Za-z]\\w*)\\s*}}");

    public MotifDeRefus {
        if (cle == null || cle.length() > LONGUEUR_MAXIMALE_DE_CLE || !FORME_DE_CLE.matcher(cle).matches()) {
            throw new IllegalArgumentException("« %s » n'est pas une clé de refus.".formatted(cle));
        }
        Objects.requireNonNull(gabarit, "Un refus se rédige.");
        parametres = List.copyOf(parametres);
        exigerLesParametresDuGabarit(cle, gabarit, parametres);
    }

    public static MotifDeRefus de(String cle, String gabarit, ParametreDeRefus... parametres) {
        return new MotifDeRefus(cle, gabarit, List.of(parametres));
    }

    /** Le refus en français, chaque paramètre remplacé par sa valeur citée. */
    public String enFrancais() {
        return rediger(gabarit, ParametreDeRefus::enFrancais);
    }

    /** Un gabarit d'une autre langue, chaque paramètre remplacé par sa valeur mise en forme par l'appelant. */
    public String rediger(String gabaritTraduit, Function<ParametreDeRefus, String> miseEnForme) {
        Map<String, ParametreDeRefus> parNom = parametres.stream()
                .collect(Collectors.toMap(ParametreDeRefus::nom, Function.identity()));
        Matcher trouve = PARAMETRE.matcher(gabaritTraduit);
        StringBuilder texte = new StringBuilder();
        while (trouve.find()) {
            ParametreDeRefus parametre = parNom.get(trouve.group(1));
            String valeur = parametre == null ? trouve.group() : miseEnForme.apply(parametre);
            trouve.appendReplacement(texte, Matcher.quoteReplacement(valeur));
        }
        return trouve.appendTail(texte).toString();
    }

    private static void exigerLesParametresDuGabarit(String cle, String gabarit, List<ParametreDeRefus> parametres) {
        TreeSet<String> attendus = new TreeSet<>();
        Matcher trouve = PARAMETRE.matcher(gabarit);
        while (trouve.find()) {
            attendus.add(trouve.group(1));
        }
        TreeSet<String> fournis = parametres.stream().map(ParametreDeRefus::nom)
                .collect(Collectors.toCollection(TreeSet::new));
        if (!attendus.equals(fournis) || fournis.size() != parametres.size()) {
            throw new IllegalArgumentException("Le refus « %s » cite %s et reçoit %s.".formatted(cle, attendus,
                    parametres.stream().map(ParametreDeRefus::nom).toList()));
        }
    }
}
