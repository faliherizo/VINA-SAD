package ca.vinaitsolution.telesoin.domain.analytique;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * US-618, critère 11.2 (ADR-0220) : le détail d'un point de tuile relit les lignes de la vue analytique — donc
 * pseudonymisées — qui composent le point.
 */
@DisplayName("Détail d'un point de tuile de tableau de bord (US-618)")
class PointAForerTest {

    private static final ColonneAnalytique ETAT = new ColonneAnalytique("etat", NatureDeColonne.TEXTE, "État");
    private static final ColonneAnalytique HEURES = new ColonneAnalytique("heures", NatureDeColonne.NOMBRE, "Délai");
    private static final ColonneAnalytique RECUE = new ColonneAnalytique("recue_a", NatureDeColonne.INSTANT, "Reçue");
    private static final ColonneAnalytique JOUR = new ColonneAnalytique("jour", NatureDeColonne.DATE, "Jour");
    private static final ColonneAnalytique PSEUDONYME = new ColonneAnalytique("usager_pseudonyme",
            NatureDeColonne.TEXTE, "Pseudonyme de l'usager");
    private static final VueAnalytique DEMANDES = new VueAnalytique("demandes", "Demandes",
            List.of(PSEUDONYME, ETAT, HEURES, RECUE, JOUR));
    private static final CatalogueAnalytique CATALOGUE = new CatalogueAnalytique(List.of(DEMANDES));
    private static final DefinitionDeRapport.Filtre LONGUES = new DefinitionDeRapport.Filtre("heures",
            OperateurDeFiltre.AU_MOINS, "2");

    private static RequeteDeGraphique graphique(TypeDeGraphique type, RegroupementDeGraphique regroupement) {
        return CATALOGUE.validerGraphique(new DefinitionDeGraphique("demandes", type, MesureDeGraphique.compte(),
                regroupement, List.of(LONGUES)));
    }

    @Test
    @DisplayName("un groupe par valeur : les filtres de la tuile, puis l'égalité au groupe, sur toutes les colonnes")
    void parValeur() {
        RequeteAnalytique detail = new PointAForer(" EN_COURS ", false, false)
                .detailDans(graphique(TypeDeGraphique.BARRES, RegroupementDeGraphique.parValeur("etat")));

        assertThat(detail.vue()).isEqualTo(DEMANDES);
        assertThat(detail.colonnes()).containsExactly(PSEUDONYME, ETAT, HEURES, RECUE, JOUR);
        assertThat(detail.compter()).isFalse();
        assertThat(detail.filtres()).extracting(RequeteAnalytique.Filtre::operateur)
                .containsExactly(OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.EGAL);
        assertThat(detail.filtres().get(1).valeur()).isEqualTo(new ValeurDeFiltre.Texte("EN_COURS"));
        assertThat(new PointAForer("3", false, false)
                .detailDans(graphique(TypeDeGraphique.BARRES, RegroupementDeGraphique.parValeur("heures")))
                .filtres().get(1).valeur()).isEqualTo(new ValeurDeFiltre.Nombre(new BigDecimal("3")));
    }

    @Test
    @DisplayName("un indicateur ne regroupe pas : son détail est la vue sous les seuls filtres de la tuile")
    void indicateur() {
        RequeteAnalytique detail = new PointAForer(null, true, false)
                .detailDans(graphique(TypeDeGraphique.INDICATEUR, null));

        assertThat(detail.filtres()).hasSize(1);
        assertThat(new PointAForer(null, false, false).etiquette()).isEmpty();
    }

    @Test
    @DisplayName("un découpage du calendrier borne le jour, le mois ou l'année du point")
    void calendaire() {
        assertThat(bornes(GranulariteDeRegroupement.JOUR, "jour", "2026-11-05"))
                .containsExactly(LocalDate.parse("2026-11-05"), LocalDate.parse("2026-11-05"));
        assertThat(bornes(GranulariteDeRegroupement.MOIS, "recue_a", "2026-02-01"))
                .containsExactly(LocalDate.parse("2026-02-01"), LocalDate.parse("2026-02-28"));
        assertThat(bornes(GranulariteDeRegroupement.ANNEE, "recue_a", "2026-01-01"))
                .containsExactly(LocalDate.parse("2026-01-01"), LocalDate.parse("2026-12-31"));
    }

    private static List<LocalDate> bornes(GranulariteDeRegroupement granularite, String colonne, String etiquette) {
        RequeteAnalytique detail = new PointAForer(etiquette, false, false).detailDans(graphique(
                TypeDeGraphique.LIGNES, new RegroupementDeGraphique(colonne, granularite)));
        assertThat(detail.filtres()).extracting(RequeteAnalytique.Filtre::operateur)
                .containsExactly(OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.AU_MOINS, OperateurDeFiltre.AU_PLUS);
        return detail.filtres().subList(1, 3).stream()
                .map(filtre -> ((ValeurDeFiltre.Jour) filtre.valeur()).valeur()).toList();
    }

    @Test
    @DisplayName("la part « autres », le groupe sans valeur et un instant exact ne se détaillent pas, en le disant")
    void refus() {
        RequeteDeGraphique parEtat = graphique(TypeDeGraphique.ANNEAU, RegroupementDeGraphique.parValeur("etat"));

        assertThatThrownBy(() -> new PointAForer("", false, true).detailDans(parEtat))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("autres");
        assertThatThrownBy(() -> new PointAForer("", true, false).detailDans(parEtat))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("sans valeur");
        assertThatThrownBy(() -> new PointAForer("2026-11-05T10:00:00Z", false, false).detailDans(graphique(
                TypeDeGraphique.BARRES, RegroupementDeGraphique.parValeur("recue_a"))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("par jour");
        assertThatThrownBy(() -> new PointAForer("novembre", false, false).detailDans(graphique(
                TypeDeGraphique.LIGNES, new RegroupementDeGraphique("jour", GranulariteDeRegroupement.MOIS))))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("AAAA-MM-JJ");
        assertThatThrownBy(() -> new PointAForer("x".repeat(201), false, false))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("200");
    }
}
