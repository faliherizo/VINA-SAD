package ca.vinaitsolution.telesoin.domain.libelle;

import static ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibellesTest.BANDEAU;
import static ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibellesTest.EN;
import static ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibellesTest.MENU;
import static ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle.FRANCAIS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Surcharges de libellés d'un établissement (critère 1.2, ADR-0087)")
class SurchargesDeLibellesTest {

    private static final Instant MIDI = Instant.parse("2026-11-24T17:00:00Z");

    private final List<SurchargeDeLibelle> historique = new ArrayList<>();

    private SurchargesDeLibelles surcharges() {
        return new SurchargesDeLibelles(CatalogueDesLibellesTest.catalogue(), historique);
    }

    @Test
    @DisplayName("surcharger puis revenir au livré : la plus récente fait foi, par clé et par langue")
    void surchargerPuisRetablir() {
        SurchargeDeLibelle gestion = surcharges().surcharger(MENU, FRANCAIS, "  Gestion  ", "admin", MIDI);
        historique.add(gestion);

        assertThat(gestion.valeur()).contains("Gestion");
        assertThat(gestion.estUnRetourAuLibelleLivre()).isFalse();
        assertThat(surcharges().enVigueur(MENU, FRANCAIS)).contains(gestion);
        assertThat(surcharges().enVigueur(MENU, EN)).isEmpty();
        assertThat(surcharges().effectifs(FRANCAIS)).containsEntry(MENU, "Gestion")
                .containsEntry(BANDEAU, "Environnement de {{nom}}");
        assertThat(surcharges().effectifs(EN)).containsEntry(MENU, "Administration");

        SurchargeDeLibelle retour = surcharges().retablir(MENU, FRANCAIS, "admin2", MIDI.plusSeconds(60));
        historique.add(retour);

        assertThat(retour.estUnRetourAuLibelleLivre()).isTrue();
        assertThat(surcharges().enVigueur(MENU, FRANCAIS)).isEmpty();
        assertThat(surcharges().effectifs(FRANCAIS)).containsEntry(MENU, "Administration");
        assertThat(surcharges().historique(MENU)).containsExactly(gestion, retour);
        assertThat(surcharges().historique(BANDEAU)).isEmpty();
        assertThat(surcharges().catalogue().cles()).contains(MENU);
    }

    @Test
    @DisplayName("revenir au livré sans surcharge en vigueur est refusé : rien à rétablir")
    void rienARetablir() {
        assertThatThrownBy(() -> surcharges().retablir(MENU, EN, "admin", MIDI))
                .isInstanceOf(LibelleInvalide.class).hasMessageContaining("affiche déjà le libellé livré");
        assertThatThrownBy(() -> surcharges().retablir(new CleDeLibelle("x.y"), EN, "admin", MIDI))
                .hasMessageContaining("Aucun libellé");
    }

    @Test
    @DisplayName("refus à la frontière : vide, trop long, multiligne, HTML ou entité, clé inconnue")
    void refus() {
        SurchargesDeLibelles surcharges = surcharges();

        assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, null, "a", MIDI)).hasMessageContaining("vide");
        assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, "   ", "a", MIDI)).hasMessageContaining("vide");
        assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, "x".repeat(1001), "a", MIDI))
                .hasMessageContaining("1001 caractères : 1000 au plus");
        assertThat(surcharges.surcharger(MENU, FRANCAIS, "x".repeat(1000), "a", MIDI).valeur()).isPresent();
        assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, "deux\nlignes", "a", MIDI))
                .hasMessageContaining("une seule ligne");
        for (String html : new String[] {"<b>Gras</b>", "a > b", "Tom &amp; Jerry", "&#60;script"}) {
            assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, html, "a", MIDI)).as(html)
                    .isInstanceOf(LibelleInvalide.class).hasMessageContaining("texte seul");
        }
        assertThat(surcharges.surcharger(MENU, FRANCAIS, "Soins & services", "a", MIDI).valeur())
                .contains("Soins & services");
        assertThatThrownBy(() -> surcharges.surcharger(new CleDeLibelle("navigation.inconnue"), FRANCAIS, "X", "a",
                MIDI)).hasMessageContaining("Aucun libellé");
        assertThatThrownBy(() -> surcharges.surcharger(MENU, new LangueDeLibelle("es"), "X", "a", MIDI))
                .hasMessageContaining("pas livrés");
    }

    @Test
    @DisplayName("les paramètres {{nom}} du libellé livré sont conservés, ni perdus ni inventés")
    void parametresConserves() {
        SurchargesDeLibelles surcharges = surcharges();

        assertThat(surcharges.surcharger(BANDEAU, FRANCAIS, "Milieu {{ nom }} : données fictives", "a", MIDI).valeur())
                .contains("Milieu {{ nom }} : données fictives");
        assertThatThrownBy(() -> surcharges.surcharger(BANDEAU, FRANCAIS, "Milieu d'essai", "a", MIDI))
                .isInstanceOf(LibelleInvalide.class)
                .hasMessageContaining("exactement les paramètres du libellé livré : {{nom}} (trouvés : aucun)");
        assertThatThrownBy(() -> surcharges.surcharger(BANDEAU, FRANCAIS, "{{nom}} et {{autre}}", "a", MIDI))
                .hasMessageContaining("trouvés : {{autre}}, {{nom}}");
        assertThatThrownBy(() -> surcharges.surcharger(MENU, FRANCAIS, "Gestion de {{nom}}", "a", MIDI))
                .hasMessageContaining(": aucun (trouvés : {{nom}})");
    }

    @Test
    @DisplayName("une surcharge porte sa clé, sa langue, sa valeur ou son retour, son auteur et son instant")
    void surchargeComplete() {
        Optional<String> texte = Optional.of("x");
        assertThatThrownBy(() -> new SurchargeDeLibelle(null, FRANCAIS, texte, "a", MIDI))
                .isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> new SurchargeDeLibelle(MENU, null, texte, "a", MIDI)).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> new SurchargeDeLibelle(MENU, FRANCAIS, null, "a", MIDI)).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> new SurchargeDeLibelle(MENU, FRANCAIS, texte, null, MIDI)).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> new SurchargeDeLibelle(MENU, FRANCAIS, texte, " ", MIDI)).isInstanceOf(LibelleInvalide.class);
        assertThatThrownBy(() -> new SurchargeDeLibelle(MENU, FRANCAIS, texte, "a", null)).isInstanceOf(LibelleInvalide.class);
    }
}
