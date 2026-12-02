package ca.vinaitsolution.telesoin.domain.travaux;

import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.MONTREAL;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.a;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.annonce;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.cle;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.fenetre;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.plage;
import static ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux.ESSAI_ET_FORMATION;
import static ca.vinaitsolution.telesoin.domain.travaux.EnvironnementDesTravaux.PRODUCTION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-586 (Devis 14.8, 17.1; ADR-0187) — l'admission d'une fenêtre, et les minutes exclues d'un mois. */
class PolitiqueDesTravauxTest {

    private static final Instant AVIS = a("2027-01-04T10:00");
    private static final PolitiqueDesTravaux POLITIQUE = new PolitiqueDesTravaux(new CalendrierOuvrable(MONTREAL,
            Set.of()));

    @Test
    @DisplayName("hors urgence, 20 jours ouvrables en essai et formation, 30 en production")
    void preavis() {
        assertThatCode(() -> admettre(annonce(ESSAI_ET_FORMATION, plage("2027-02-02T00:00", "2027-02-02T01:00"),
                false, false))).doesNotThrowAnyException();
        Throwable refus = catchThrowable(() -> admettre(annonce(PRODUCTION,
                plage("2027-02-15T23:00", "2027-02-16T01:00"), false, false)));
        assertThat(refus).isInstanceOf(AvisTropTardif.class);
        assertThat(cle(refus)).isEqualTo("refus.domaine.travaux.preavis-insuffisant");
        assertThat(((RegleMetierViolee) refus).motif().orElseThrow().parametres()).containsExactly(
                ParametreDeRefus.texte("environnement", "PRODUCTION"), ParametreDeRefus.nombre("jours", 30),
                ParametreDeRefus.jour("admis", LocalDate.parse("2027-02-16")));
    }

    @Test
    @DisplayName("des travaux urgents se passent du préavis; une fenêtre exclue exige 7 jours civils")
    void urgenceEtExclusion() {
        assertThatCode(() -> admettre(annonce(PRODUCTION, plage("2027-01-04T10:01", "2027-01-04T11:00"), true,
                false))).doesNotThrowAnyException();
        Throwable refus = catchThrowable(() -> admettre(annonce(PRODUCTION,
                plage("2027-01-11T09:59", "2027-01-11T11:00"), true, true)));
        assertThat(refus).isInstanceOf(AvisTropTardif.class);
        assertThat(cle(refus)).isEqualTo("refus.domaine.travaux.preavis-d-exclusion-insuffisant");
        assertThatCode(() -> admettre(annonce(PRODUCTION, plage("2027-01-11T10:00", "2027-01-11T11:00"), true,
                true))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("des travaux s'annoncent avant leur début")
    void debutPasse() {
        assertThat(cle(catchThrowable(() -> admettre(annonce(PRODUCTION,
                plage("2027-01-04T10:00", "2027-01-04T11:00"), true, false)))))
                .isEqualTo("refus.domaine.travaux.debut-passe");
    }

    @Test
    @DisplayName("le plafond de 4 h se juge dans chaque mois que la fenêtre touche")
    void plafond() {
        List<FenetreDeTravaux> existantes = List.of(
                fenetre(PRODUCTION, plage("2027-04-10T01:00", "2027-04-10T04:30"), true),
                fenetre(PRODUCTION, plage("2027-03-10T01:00", "2027-03-10T03:00"), true));
        Throwable refus = catchThrowable(() -> POLITIQUE.exigerAdmissible(annonce(PRODUCTION,
                plage("2027-03-31T23:00", "2027-04-01T01:00"), false, true), AVIS, existantes));
        assertThat(refus).isInstanceOf(PlafondMensuelDepasse.class);
        assertThat(((RegleMetierViolee) refus).motif().orElseThrow().parametres()).containsExactly(
                ParametreDeRefus.nombre("minutes", 210 + 60), ParametreDeRefus.texte("mois", "2027-04"),
                ParametreDeRefus.nombre("plafond", 240));
    }

    @Test
    @DisplayName("les exclusions du mois : fenêtres exclues, non annulées, de l'environnement, qui touchent le mois")
    void exclusions() {
        FenetreDeTravaux annulee = fenetre(PRODUCTION, plage("2027-03-02T01:00", "2027-03-02T02:00"), true)
                .annuler(new FenetreDeTravaux.Signature("a", a("2027-03-01T00:00")));
        FenetreDeTravaux retenue = fenetre(PRODUCTION, plage("2027-03-05T01:00", "2027-03-05T02:30"), true);
        List<FenetreDeTravaux> fenetres = List.of(annulee, retenue,
                fenetre(PRODUCTION, plage("2027-03-06T01:00", "2027-03-06T02:00"), false),
                fenetre(ESSAI_ET_FORMATION, plage("2027-03-07T01:00", "2027-03-07T02:00"), true),
                fenetre(PRODUCTION, plage("2027-04-07T01:00", "2027-04-07T02:00"), true));
        ExclusionsDuMois mars = POLITIQUE.exclusions(PRODUCTION, YearMonth.parse("2027-03"), fenetres);
        assertThat(mars.minutesExclues()).isEqualTo(90);
        assertThat(mars.plafondEnMinutes()).isEqualTo(240);
        assertThat(mars.environnement()).isEqualTo(PRODUCTION);
        assertThat(mars.mois()).isEqualTo(YearMonth.parse("2027-03"));
        assertThat(mars.fenetres()).containsExactly(new ExclusionsDuMois.FenetreExclue(retenue.identifiant(),
                retenue.annonce().plage().debut(), retenue.annonce().plage().fin(), 90));
    }

    private static void admettre(AnnonceDeTravaux annonce) {
        POLITIQUE.exigerAdmissible(annonce, AVIS, List.of());
    }
}
