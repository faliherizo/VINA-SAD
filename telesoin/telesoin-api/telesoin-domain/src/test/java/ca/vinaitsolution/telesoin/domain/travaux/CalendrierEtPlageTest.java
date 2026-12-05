package ca.vinaitsolution.telesoin.domain.travaux;

import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.MONTREAL;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.a;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.cle;
import static ca.vinaitsolution.telesoin.domain.travaux.TravauxDEssai.plage;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.partage.JoursFeries;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** US-586 (ADR-0187) — les jours ouvrables du préavis, et la plage d'une fenêtre. */
class CalendrierEtPlageTest {

    @Test
    @DisplayName("un calendrier a un fuseau; ses jours fériés sont facultatifs")
    void calendrier() {
        assertThat(cle(catchThrowable(() -> new CalendrierOuvrable(null, Set.of()))))
                .isEqualTo("refus.domaine.travaux.calendrier-sans-fuseau");
        assertThat(new CalendrierOuvrable(MONTREAL, (JoursFeries) null).joursFeries().dates()).isEmpty();
        assertThat(new CalendrierOuvrable(MONTREAL, (Set<LocalDate>) null).joursFeries().dates()).isEmpty();
    }

    @Test
    @DisplayName("la liste des jours fériés est relue à chaque calcul : une inscription vaut sans redémarrage")
    void listeRelue() {
        Set<LocalDate> liste = new HashSet<>();
        CalendrierOuvrable calendrier = new CalendrierOuvrable(MONTREAL, () -> Set.copyOf(liste));
        LocalDate lundi = LocalDate.of(2027, 1, 4);
        assertThat(calendrier.estOuvrable(lundi)).isTrue();
        liste.add(lundi);
        assertThat(calendrier.estOuvrable(lundi)).isFalse();
    }

    @Test
    @DisplayName("ni le samedi, ni le dimanche, ni un jour férié ne sont ouvrables")
    void joursOuvrables() {
        CalendrierOuvrable calendrier = new CalendrierOuvrable(MONTREAL, Set.of(LocalDate.parse("2027-01-18")));
        assertThat(calendrier.estOuvrable(LocalDate.parse("2027-01-15"))).isTrue();
        assertThat(calendrier.estOuvrable(LocalDate.parse("2027-01-16"))).isFalse();
        assertThat(calendrier.estOuvrable(LocalDate.parse("2027-01-17"))).isFalse();
        assertThat(calendrier.estOuvrable(LocalDate.parse("2027-01-18"))).isFalse();
    }

    @Test
    @DisplayName("des travaux admis le lendemain du n-ième jour ouvrable qui suit l'avis")
    void premierJourAdmis() {
        CalendrierOuvrable calendrier = new CalendrierOuvrable(MONTREAL, Set.of());
        assertThat(calendrier.premierJourAdmis(LocalDate.parse("2027-01-04"), 2)).isEqualTo("2027-01-07");
        assertThat(calendrier.premierJourAdmis(LocalDate.parse("2027-01-08"), 1)).isEqualTo("2027-01-12");
        assertThat(calendrier.premierJourAdmis(LocalDate.parse("2027-01-04"), 20)).isEqualTo("2027-02-02");
        assertThat(calendrier.premierJourAdmis(LocalDate.parse("2027-01-04"), 30)).isEqualTo("2027-02-16");
    }

    @Test
    @DisplayName("une plage a un début, une fin qui le suit, et dure au plus 12 heures")
    void plageBienFormee() {
        assertThat(cle(catchThrowable(() -> new PlageDeTravaux(null, a("2027-01-05T06:00")))))
                .isEqualTo("refus.domaine.travaux.fin-apres-debut");
        assertThat(cle(catchThrowable(() -> new PlageDeTravaux(a("2027-01-05T06:00"), null))))
                .isEqualTo("refus.domaine.travaux.fin-apres-debut");
        assertThat(cle(catchThrowable(() -> plage("2027-01-05T06:00", "2027-01-05T06:00"))))
                .isEqualTo("refus.domaine.travaux.fin-apres-debut");
        assertThat(cle(catchThrowable(() -> plage("2027-01-05T06:00", "2027-01-05T18:01"))))
                .isEqualTo("refus.domaine.travaux.duree-maximale");
        assertThat(plage("2027-01-05T06:00", "2027-01-05T18:00").dureeEnMinutes()).isEqualTo(720);
    }

    @Test
    @DisplayName("les minutes d'un mois : la part de la plage qui y tombe, au calendrier de Montréal")
    void minutesDuMois() {
        PlageDeTravaux aCheval = plage("2027-03-31T23:00", "2027-04-01T03:00");
        assertThat(aCheval.minutesDans(YearMonth.parse("2027-03"), MONTREAL)).isEqualTo(60);
        assertThat(aCheval.minutesDans(YearMonth.parse("2027-04"), MONTREAL)).isEqualTo(180);
        assertThat(aCheval.minutesDans(YearMonth.parse("2027-05"), MONTREAL)).isZero();
        assertThat(aCheval.minutesDans(YearMonth.parse("2027-02"), MONTREAL)).isZero();
        assertThat(plage("2027-03-10T01:00", "2027-03-10T02:00").minutesDans(YearMonth.parse("2027-03"), MONTREAL))
                .isEqualTo(60);
    }

    @Test
    @DisplayName("une plage contient son début, pas sa fin")
    void contient() {
        PlageDeTravaux plage = plage("2027-01-05T06:00", "2027-01-05T08:00");
        assertThat(plage.contient(a("2027-01-05T05:59"))).isFalse();
        assertThat(plage.contient(a("2027-01-05T06:00"))).isTrue();
        assertThat(plage.contient(a("2027-01-05T08:00"))).isFalse();
    }

    @Test
    @DisplayName("l'environnement servi par une instance, selon qu'elle est de production")
    void environnementServi() {
        assertThat(EnvironnementDesTravaux.servi(true)).isEqualTo(EnvironnementDesTravaux.PRODUCTION);
        assertThat(EnvironnementDesTravaux.servi(false)).isEqualTo(EnvironnementDesTravaux.ESSAI_ET_FORMATION);
        assertThat(EnvironnementDesTravaux.PRODUCTION.joursOuvrablesDePreavis()).isEqualTo(30);
        assertThat(EnvironnementDesTravaux.ESSAI_ET_FORMATION.joursOuvrablesDePreavis()).isEqualTo(20);
    }
}
