package ca.vinaitsolution.telesoin.application.organisation;

import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.ICI;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.JOUR;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.NUIT;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U1;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U2;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.U3;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.intervenante;
import static ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai.systeme;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.alerte.DelaisDePriseEnCharge;
import ca.vinaitsolution.telesoin.application.doubles.ParametresSadParLieuDEssai;
import ca.vinaitsolution.telesoin.application.intervention.SeuilDeNoteTardive;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsDeLEtablissement;
import ca.vinaitsolution.telesoin.application.planification.RegleDesConflitsEnVigueur;
import ca.vinaitsolution.telesoin.application.planification.SuivreLaRouteExecutee;
import ca.vinaitsolution.telesoin.application.planification.ToleranceDEcartDeRoute;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeDeLEtablissement;
import ca.vinaitsolution.telesoin.application.tournee.ReglesDeLaTourneeEnVigueur;
import ca.vinaitsolution.telesoin.application.usager.ParametresAuLieu;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.organisation.CibleDeSurcharge;
import ca.vinaitsolution.telesoin.domain.planification.GraviteDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.NatureDeConflit;
import ca.vinaitsolution.telesoin.domain.planification.RegleDesConflits;
import ca.vinaitsolution.telesoin.domain.tournee.ReglesDeLaTournee;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * US-613 (ADR-0214) — chacun des cinq paramètres SAD se lit au lieu de ce qu'il règle : la gravité des conflits et la
 * tolérance d'écart de route à l'unité de l'équipe, le seuil de note tardive et les délais cibles au territoire de
 * l'usager, la durée hors ligne au port d'attache de l'intervenante. Leur pendant « pour tout l'établissement » reste
 * le repli des cas d'utilisation construits sans lecture par lieu.
 */
@DisplayName("Les cinq paramètres SAD lus par lieu (US-613)")
class LecteursDesParametresParLieuTest {

    private static final String PLANIFICATION = RegleDesConflitsDeLEtablissement.MODULE;

    @Nested
    @DisplayName("gravité des conflits, à l'unité de l'équipe")
    class Conflits {

        @Test
        @DisplayName("une unité bloque ce que l'établissement se contente de signaler")
        void parUnite() {
            String chevauchement = NatureDeConflit.CHEVAUCHEMENT.parametre();
            ParametresAuLieu lieux = new ParametresSadParLieuDEssai()
                    .surcharger(CibleDeSurcharge.unite("CLSC-PAB"), PLANIFICATION, chevauchement, "BLOCAGE")
                    .lieux();
            RegleDesConflitsEnVigueur regles = RegleDesConflitsDeLEtablissement.desLieux(lieux);

            assertThat(regles.pour(systeme(), NUIT).gravite(NatureDeConflit.CHEVAUCHEMENT))
                    .isEqualTo(GraviteDeConflit.BLOCAGE);
            assertThat(regles.pour(systeme(), JOUR).gravite(NatureDeConflit.CHEVAUCHEMENT))
                    .isEqualTo(GraviteDeConflit.AVERTISSEMENT);
            assertThat(regles.pour(systeme(), NUIT).gravite(NatureDeConflit.COMPETENCE_MANQUANTE))
                    .as("une nature non réglée garde son défaut").isEqualTo(GraviteDeConflit.BLOCAGE);
        }

        @Test
        @DisplayName("chaque nature de conflit déclare son paramètre; « partout » vaut pour toutes les équipes")
        void parametresEtPartout() {
            assertThat(RegleDesConflitsDeLEtablissement.parametres()).hasSize(NatureDeConflit.values().length)
                    .contains("conflitChevauchement", "conflitRegleDeTravail");
            RegleDesConflits bloquante = new RegleDesConflits(Map.of(NatureDeConflit.CHEVAUCHEMENT,
                    GraviteDeConflit.BLOCAGE));
            RegleDesConflitsEnVigueur partout = RegleDesConflitsEnVigueur.partout(etablissement -> bloquante);
            assertThat(partout.pour(systeme(), NUIT)).isSameAs(bloquante);
            assertThat(partout.pour(systeme(), JOUR)).isSameAs(bloquante);
        }
    }

    @Nested
    @DisplayName("tolérance d'écart de route, à l'unité de l'équipe")
    class Tolerance {

        @Test
        @DisplayName("unité, puis territoire, puis établissement")
        void parLieu() {
            String tolerance = SuivreLaRouteExecutee.PARAMETRE_TOLERANCE;
            ToleranceDEcartDeRoute lue = SuivreLaRouteExecutee.toleranceDesLieux(new ParametresSadParLieuDEssai()
                    .surcharger(CibleDeSurcharge.territoire("GASPE"), PLANIFICATION, tolerance, "30")
                    .surcharger(CibleDeSurcharge.unite("CLSC-GAS"), PLANIFICATION, tolerance, "5")
                    .lieux());

            assertThat(lue.pour(systeme(), NUIT)).hasMinutes(30);
            assertThat(lue.pour(systeme(), JOUR)).hasMinutes(5);
            assertThat(ToleranceDEcartDeRoute.partout(etablissement -> Duration.ofMinutes(9)).pour(systeme(), JOUR))
                    .hasMinutes(9);
        }
    }

    @Nested
    @DisplayName("seuil de note tardive, au territoire de l'usager")
    class NoteTardive {

        @Test
        @DisplayName("le territoire de résidence l'emporte; sans territoire, l'établissement")
        void parTerritoire() {
            String seuil = SeuilDeNoteTardive.PARAMETRE;
            SeuilDeNoteTardive lu = SeuilDeNoteTardive.desLieux(new ParametresSadParLieuDEssai()
                    .etablissement(SeuilDeNoteTardive.MODULE, seuil, "720")
                    .surcharger(CibleDeSurcharge.territoire("GASPE"), SeuilDeNoteTardive.MODULE, seuil, "240")
                    .lieux());

            assertThat(lu.seuil(systeme(), U1)).hasMinutes(240);
            assertThat(lu.seuil(systeme(), U2)).hasMinutes(720);
            assertThat(lu.seuil(systeme(), U3)).hasMinutes(720);
            assertThat(lu.seuil(ICI)).hasMinutes(720);
        }

        @Test
        @DisplayName("sans lecture par lieu, le seuil d'un usager est celui de l'établissement")
        void parDefaut() {
            assertThat(SeuilDeNoteTardive.parDefaut().seuil(systeme(), U1))
                    .hasMinutes(SeuilDeNoteTardive.DEFAUT_MINUTES);
        }
    }

    @Nested
    @DisplayName("délais cibles de prise en charge, au territoire de l'usager")
    class DelaisCibles {

        @Test
        @DisplayName("lus d'un coup pour une page : le territoire de chaque usager, sinon le défaut")
        void parTerritoire() {
            String critique = DelaisDePriseEnCharge.parametre(NiveauAlerte.CRITIQUE);
            DelaisDePriseEnCharge delais = DelaisDePriseEnCharge.desLieux(new ParametresSadParLieuDEssai()
                    .surcharger(CibleDeSurcharge.territoire("GASPE"), DelaisDePriseEnCharge.MODULE, critique, "30")
                    .lieux());

            Map<?, Map<NiveauAlerte, Duration>> lus = delais.parUsager(systeme(), Set.of(U1, U2));
            assertThat(lus.get(U1).get(NiveauAlerte.CRITIQUE)).hasMinutes(30);
            assertThat(lus.get(U1).get(NiveauAlerte.URGENTE))
                    .hasMinutes(NiveauAlerte.URGENTE.delaiPriseEnChargeMinutes());
            assertThat(lus.get(U2).get(NiveauAlerte.CRITIQUE)).hasMinutes(60);
            assertThat(delais.delai(ICI, NiveauAlerte.CRITIQUE)).as("l'établissement").hasMinutes(60);
        }

        @Test
        @DisplayName("sans lecture par lieu, chaque usager reçoit les délais de l'établissement")
        void parDefaut() {
            Map<?, Map<NiveauAlerte, Duration>> lus = DelaisDePriseEnCharge.parDefaut().parUsager(systeme(),
                    Set.of(U1, U3));
            assertThat(lus).hasSize(2);
            assertThat(lus.get(U3).get(NiveauAlerte.CRITIQUE)).hasMinutes(60);
            assertThat(DelaisDePriseEnCharge.parametres()).hasSize(NiveauAlerte.values().length)
                    .contains("delaiPriseEnChargeCritiqueMinutes");
        }
    }

    @Nested
    @DisplayName("durée hors ligne du paquet, au port d'attache de l'intervenante")
    class DureeHorsLigne {

        @Test
        @DisplayName("l'unité du port d'attache l'emporte; sans port d'attache, l'établissement")
        void parPortDAttache() {
            String conservation = ReglesDeLaTourneeDeLEtablissement.CONSERVATION;
            ReglesDeLaTourneeEnVigueur regles = ReglesDeLaTourneeDeLEtablissement.desLieux(
                    new ParametresSadParLieuDEssai()
                            .etablissement(ReglesDeLaTourneeDeLEtablissement.MODULE, conservation, "24")
                            .surcharger(CibleDeSurcharge.unite("CLSC-PAB"), ReglesDeLaTourneeDeLEtablissement.MODULE,
                                    conservation, "8")
                            .lieux());

            assertThat(regles.pour(intervenante("inf.a"), "inf.a").conservation()).hasHours(8);
            assertThat(regles.pour(intervenante("inf.b"), "inf.b").conservation()).hasHours(24);
            ReglesDeLaTournee fixes = new ReglesDeLaTournee(1, Duration.ofHours(3));
            assertThat(ReglesDeLaTourneeEnVigueur.partout(etablissement -> fixes).pour(systeme(), "inf.a"))
                    .isSameAs(fixes);
        }
    }
}
