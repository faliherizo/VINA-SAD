package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La pagination telle qu'elle est rendue aux écrans.
 *
 * <p>Ce qui compte ici est le calcul du nombre de pages et de la page suivante : une erreur d'une
 * unité fait disparaître les derniers usagers d'une liste, et personne ne s'en aperçoit — la liste
 * paraît simplement complète.
 */
@DisplayName("Page de résultats")
class PageTest {

    @Test
    @DisplayName("le nombre de pages arrondit vers le haut : un reste occupe une page entière")
    void nombreDePagesArrondiVersLeHaut() {
        assertThat(new Page<>(List.of(), 0, 25, 0).nombreDePages()).isZero();
        assertThat(new Page<>(List.of(), 0, 25, 1).nombreDePages()).isEqualTo(1);
        assertThat(new Page<>(List.of(), 0, 25, 25).nombreDePages()).isEqualTo(1);
        assertThat(new Page<>(List.of(), 0, 25, 26).nombreDePages())
                .as("un seul élément de plus ouvre une deuxième page")
                .isEqualTo(2);
        assertThat(new Page<>(List.of(), 0, 25, 400).nombreDePages()).isEqualTo(16);
    }

    @Test
    @DisplayName("la page suivante existe tant que le total dépasse ce qui a été servi")
    void pageSuivante() {
        assertThat(new Page<>(List.of(), 0, 25, 25).aUnePageSuivante()).isFalse();
        assertThat(new Page<>(List.of(), 0, 25, 26).aUnePageSuivante()).isTrue();
        assertThat(new Page<>(List.of(), 1, 25, 50).aUnePageSuivante()).isFalse();
        assertThat(new Page<>(List.of(), 1, 25, 51).aUnePageSuivante()).isTrue();
    }

    @Test
    @DisplayName("un très grand total ne déborde pas le calcul de la page suivante")
    void grandTotalSansDebordement() {
        /*
         * numeroPage * taillePage se calcule en long : en int, un parc de plusieurs millions de
         * mesures ferait repasser le produit en négatif et la dernière page annoncerait une suite
         * qui n'existe pas.
         */
        Page<String> derniere = new Page<>(List.of(), 2_000_000, 200, 400_000_000L);

        assertThat(derniere.aUnePageSuivante()).isFalse();
    }

    @Test
    @DisplayName("une page mal formée est refusée")
    void refuseUnePageMalFormee() {
        assertThatThrownBy(() -> new Page<>(List.of(), -1, 25, 0))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Page<>(List.of(), 0, 0, 0))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Page<>(List.of(), 0, 25, -1))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("ses éléments sont recopiés et figés")
    void elementsRecopies() {
        List<String> mutable = new ArrayList<>(List.of("a", "b"));
        Page<String> page = new Page<>(mutable, 0, 25, 2);

        mutable.clear();

        assertThat(page.elements()).containsExactly("a", "b");
        assertThat(page.estVide()).isFalse();
        assertThatThrownBy(() -> page.elements().clear())
                .isInstanceOf(UnsupportedOperationException.class);
        assertThat(new Page<>(null, 0, 25, 0).elements()).isEmpty();
    }

    @Test
    @DisplayName("vide() et de() reprennent la pagination demandée")
    void fabriques() {
        Pagination pagination = new Pagination(2, 10);

        Page<String> vide = Page.vide(pagination);
        assertThat(vide.estVide()).isTrue();
        assertThat(vide.numeroPage()).isEqualTo(2);
        assertThat(vide.taillePage()).isEqualTo(10);
        assertThat(vide.total()).isZero();

        Page<String> servie = Page.de(List.of("a"), pagination, 21);
        assertThat(servie.elements()).containsExactly("a");
        assertThat(servie.total()).isEqualTo(21);
        assertThat(servie.nombreDePages()).isEqualTo(3);
    }

    @Test
    @DisplayName("transformer change les éléments sans toucher au décompte")
    void transformer() {
        /*
         * Le total est celui de la requête, pas celui de la tranche : le remplacer par
         * elements.size() ferait afficher « 2 résultats » sur une recherche qui en a des milliers.
         */
        Page<Integer> longueurs = Page.de(List.of("abc", "de"), new Pagination(1, 2), 500)
                .transformer(String::length);

        assertThat(longueurs.elements()).containsExactly(3, 2);
        assertThat(longueurs.total()).isEqualTo(500);
        assertThat(longueurs.numeroPage()).isEqualTo(1);
        assertThat(longueurs.taillePage()).isEqualTo(2);
    }
}
