package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Ce que les cas partagés ne disent pas : l'objet {@link Expression} lui-même, l'écriture des valeurs
 * et les bornes qui ne s'expriment pas commodément en JSON.
 */
@DisplayName("Langage d'expressions — objet, valeurs et bornes")
class ExpressionTest {

    private static final long AUJOURDHUI = LocalDate.of(2026, 11, 19).toEpochDay();

    private static Valeur evaluer(String source, Map<String, Valeur> variables) {
        return Expression.analyser(source).evaluer(new Environnement() {
            @Override
            public Valeur valeurDe(String code) {
                return variables.getOrDefault(code, Valeur.NUL);
            }

            @Override
            public long aujourdhui() {
                return AUJOURDHUI;
            }
        });
    }

    @Test
    @DisplayName("garde le texte nettoyé, énumère ses références et se compare par son texte")
    void objet() {
        Expression expression = Expression.analyser("  somme(A, B) > A ou non vide(C) et -D < 1 ou 'x' = E ");

        assertThat(expression.source()).isEqualTo("somme(A, B) > A ou non vide(C) et -D < 1 ou 'x' = E");
        assertThat(expression.toString()).isEqualTo(expression.source());
        assertThat(expression.references()).containsExactly("A", "B", "C", "D", "E");
        assertThat(expression).isEqualTo(Expression.analyser("somme(A, B) > A ou non vide(C) et -D < 1 ou 'x' = E"))
                .hasSameHashCodeAs(Expression.analyser("somme(A, B) > A ou non vide(C) et -D < 1 ou 'x' = E"))
                .isNotEqualTo(Expression.analyser("1"))
                .isNotEqualTo("somme(A, B)");
    }

    @Test
    @DisplayName("refuse une expression absente, en la situant au début")
    void absente() {
        assertThatThrownBy(() -> Expression.analyser(null))
                .isInstanceOfSatisfying(ExpressionInvalide.class, erreur -> {
                    assertThat(erreur.position()).isZero();
                    assertThat(erreur).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("position 0");
                });
    }

    @Test
    @DisplayName("refuse un appel de plus de cinquante arguments, avant même d'en vérifier l'arité")
    void tropDArguments() {
        String appel = "somme(" + "1,".repeat(50) + "1)";

        assertThatThrownBy(() -> Expression.analyser(appel))
                .isInstanceOfSatisfying(ExpressionInvalide.class, erreur -> {
                    assertThat(erreur.position()).isZero();
                    assertThat(erreur).hasMessageContaining("au plus 50 arguments");
                });
        assertThat(evaluer("somme(" + "1,".repeat(49) + "1)", Map.of()).decrire()).isEqualTo("nombre:50");
    }

    @Test
    @DisplayName("dit l'arité attendue : exacte, ou en intervalle")
    void arite() {
        assertThatThrownBy(() -> Expression.analyser("abs()")).hasMessageContaining("« abs » attend 1 argument(s)");
        assertThatThrownBy(() -> Expression.analyser("max()")).hasMessageContaining("« max » attend de 1 à 50");
    }

    @Test
    @DisplayName("ne trouve rien d'égal dans une liste qui ne contient que des inconnus ou des listes")
    void egalitesSansObjet() {
        Valeur liste = new Valeur.Liste(List.of(Valeur.NUL, new Valeur.Liste(List.of())));

        assertThat(evaluer("contient(L, 'A')", Map.of("L", liste))).isEqualTo(Valeur.FAUX);
        assertThat(evaluer("contient(L, M)", Map.of("L", liste, "M", new Valeur.Liste(List.of()))))
                .isEqualTo(Valeur.FAUX);
        assertThat(evaluer("vide(V)", Map.of("V", Valeur.VRAI))).isEqualTo(Valeur.FAUX);
        assertThat(evaluer("numerique(V)", Map.of("V", new Valeur.Jour(3)))).isEqualTo(Valeur.NUL);
        assertThat(evaluer("si(1, 2, 3)", Map.of())).isEqualTo(Valeur.NUL);
    }

    @Test
    @DisplayName("écrit chaque nature de valeur pour la fiche et pour la comparaison")
    void ecriture() {
        Valeur liste = new Valeur.Liste(List.of(Valeur.nombre(1.5), Valeur.NUL, new Valeur.Texte("A"),
                Valeur.FAUX, new Valeur.Jour(0)));

        assertThat(liste.decrire()).isEqualTo("liste:[nombre:1.5,nul,texte:A,booleen:faux,jour:1970-01-01]");
        assertThat(Formatage.pourLaFiche(liste)).isEqualTo("1.5,A,NON,1970-01-01");
        assertThat(Formatage.pourLaFiche(Valeur.VRAI)).isEqualTo("OUI");
        assertThat(Formatage.pourLaFiche(Valeur.NUL)).isEmpty();
        assertThat(Formatage.nombre(-2.0)).isEqualTo("-2");
        assertThat(Formatage.nombre(3e14 + 0.5)).isEqualTo("300000000000000.5");
    }

    @Test
    @DisplayName("borne les nombres : ni infini, ni non-nombre, ni zéro négatif")
    void bornes() {
        assertThat(Valeur.nombre(Double.NaN)).isEqualTo(Valeur.NUL);
        assertThat(Valeur.nombre(Double.POSITIVE_INFINITY)).isEqualTo(Valeur.NUL);
        assertThat(Valeur.nombre(-1e15)).isEqualTo(new Valeur.Nombre(-1e15));
        assertThat(Valeur.nombre(-0.0)).isEqualTo(new Valeur.Nombre(0.0));
        assertThat(Valeur.booleen(true)).isSameAs(Valeur.VRAI);
    }

    @Test
    @DisplayName("lit les jours et les nombres saisis, et rien d'autre")
    void lectures() {
        assertThat(Fonctions.jour(null)).isEqualTo(Valeur.NUL);
        assertThat(Fonctions.jour("2024-02-29")).isEqualTo(new Valeur.Jour(LocalDate.of(2024, 2, 29).toEpochDay()));
        assertThat(Fonctions.nombreSaisi(null)).isEqualTo(Valeur.NUL);
        assertThat(Fonctions.nombreSaisi("-3,25")).isEqualTo(new Valeur.Nombre(-3.25));
    }

    @Test
    @DisplayName("évalue sans jamais rien exécuter : un nom de méthode n'est qu'un code inconnu")
    void injection() {
        assertThat(evaluer("getClass", Map.of())).isEqualTo(Valeur.NUL);
        assertThatThrownBy(() -> Expression.analyser("getClass()")).hasMessageContaining("n'existe pas");
        assertThatThrownBy(() -> Expression.analyser("Runtime.exec('rm')")).isInstanceOf(ExpressionInvalide.class);
        assertThatThrownBy(() -> Expression.analyser("'a' + `b`")).isInstanceOf(ExpressionInvalide.class);
    }
}
