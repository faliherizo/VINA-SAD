package ca.vinaitsolution.telesoin.documentation;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.documentation.ArticleDAide;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * Critère 1.2 (ADR-0122) — le mode d'emploi traduit a <strong>la même structure</strong> que le français : mêmes
 * sections dans le même ordre, mêmes écrans (le chemin qui sert d'ancre à l'aide contextuelle et au lien de
 * retour), mêmes rôles, autant d'étapes, et les mêmes liens et codes cités dans le texte.
 *
 * <p>Une traduction qui perd une étape, renomme un chemin ou réécrit une adresse d'API ferait lire en anglais
 * un mode d'emploi qui ne dit plus la même chose; ces écarts sont nommés ici, page par page. Que la traduction
 * soit <em>juste</em> ne se vérifie pas ainsi : elle n'a pas été relue par une personne de langue anglaise.
 */
@DisplayName("Critère 1.2 — mode d'emploi traduit, même structure que le français")
class ModeDEmploiTraduitTest {

    /** Liens et repères qui survivent à la traduction : adresses, codes en capitales, codes LOINC, code cité. */
    private static final Pattern REPERES = Pattern.compile(
            "https?://\\S+|(?<![\\w/])/(?:api|[a-z])[\\w/{}:.\\-]*|`[^`]+`|\\b[A-Z][A-Z0-9_]{3,}\\b|\\b\\d+-\\d\\b");

    /** Gabarits de saisie qu'une langue peut écrire autrement (AAAA → YYYY). */
    private static final List<String> GABARITS = List.of("AAAA", "YYYY", "NNNNNN");

    private static ModeDEmploiLivre livre;

    @BeforeAll
    static void charger() throws Exception {
        livre = ModeDEmploiLivre.charger();
    }

    static List<LangueDeLibelle> traductions() {
        return livre.langues.stream().filter(langue -> !langue.equals(LangueDeLibelle.FRANCAIS)).toList();
    }

    @Test
    @DisplayName("l'anglais est livré : chaque module documenté en français l'est en anglais")
    void anglaisLivre() {
        LangueDeLibelle anglais = new LangueDeLibelle("en");
        assertThat(traductions()).contains(anglais);
        List<String> enFrancais = livre.articles(anglais).stream()
                .filter(article -> !article.langue().equals(anglais))
                .map(article -> article.rattachement().module().valeur())
                .distinct()
                .toList();

        assertThat(enFrancais).as("modules encore servis en français aux personnes qui ont choisi l'anglais")
                .isEmpty();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("traductions")
    @DisplayName("mêmes sections, mêmes écrans, mêmes rôles, autant d'étapes, mêmes liens et codes")
    void memeStructure(LangueDeLibelle langue) {
        List<ArticleDAide> francais = livre.articles;
        List<ArticleDAide> traduits = livre.articles(langue);
        assertThat(traduits).hasSameSizeAs(francais);

        List<String> ecarts = new ArrayList<>();
        for (int rang = 0; rang < francais.size(); rang++) {
            ecarts.addAll(ecarts(francais.get(rang), traduits.get(rang)));
        }

        assertThat(ecarts).as("écarts de structure entre le français et %s", langue).isEmpty();
    }

    private static List<String> ecarts(ArticleDAide francais, ArticleDAide traduit) {
        String ou = francais.rattachement().module().valeur() + " « " + francais.section().titre() + " »";
        List<String> ecarts = new ArrayList<>();
        if (!francais.rattachement().equals(traduit.rattachement())) {
            ecarts.add(ou + " : rattachement " + traduit.rattachement());
        }
        if (!francais.section().roles().equals(traduit.section().roles())) {
            ecarts.add(ou + " : rôles " + traduit.section().roles());
        }
        if (francais.section().contenu().lines().count() != traduit.section().contenu().lines().count()) {
            ecarts.add(ou + " : nombre d'étapes");
        }
        List<String> attendus = reperes(francais.section().titre() + " " + francais.section().contenu());
        List<String> lus = reperes(traduit.section().titre() + " " + traduit.section().contenu());
        if (!attendus.equals(lus)) {
            ecarts.add(ou + " : liens et codes " + attendus + " ≠ " + lus);
        }
        return ecarts;
    }

    private static List<String> reperes(String texte) {
        List<String> reperes = new ArrayList<>();
        Matcher trouve = REPERES.matcher(texte);
        while (trouve.find()) {
            String repere = trouve.group().replaceAll("[.,;:)»]+$", "");
            if (!GABARITS.contains(repere)) {
                reperes.add(repere);
            }
        }
        reperes.sort(String::compareTo);
        return reperes;
    }
}
