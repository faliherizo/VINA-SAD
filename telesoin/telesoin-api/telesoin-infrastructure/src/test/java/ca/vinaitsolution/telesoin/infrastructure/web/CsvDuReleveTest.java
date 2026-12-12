package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAdresse;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueAffectation;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueChoix;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueEquipe;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueRendezVous;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueTache;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.VueUsager;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Relevé des horaires en CSV : lisible par un tableur, sans injection de formule (17.6, ADR-0231)")
class CsvDuReleveTest {

    private static ReleveDesHoraires releve(VueRendezVous... rendezVous) {
        return new ReleveDesHoraires("telesoin.releve-des-horaires", "1.0", "ESSAI", "releve-des-horaires",
                Instant.parse("2026-12-12T07:30:00Z"), "America/Toronto",
                new ReleveDesHoraires.Fenetre("2026-12-11", "2026-12-26"),
                new ReleveDesHoraires.Pagination(0, 1000, rendezVous.length, rendezVous.length, 1, false),
                List.of(rendezVous));
    }

    private static VueRendezVous visiteDeLouise() {
        VueAdresse adresse = new VueAdresse("12, rue des Érables; Gaspé (Québec) G4X 1A1", "12, rue des Érables", null,
                "Gaspé", "QC", "G4X 1A1", "Sonner \"deux fois\"");
        return new VueRendezVous("rv-1", "int-1", "2026-12-12", "09:00", "09:45", "2026-12-12T09:00:00-05:00",
                "2026-12-12T09:45:00-05:00", 45, "PREVU", "Prévu", new VueEquipe("eq-1", "Secteur Nord"),
                List.of(new VueAffectation("inf.a", "Julie Tremblay"), new VueAffectation("inf.b", null)),
                new VueUsager("u-1", "Tremblay", "Louise", adresse), "Domicile",
                new VueChoix("SOINS_INFIRMIERS", "Soins infirmiers"), new VueChoix("PRESENCE", "En présence"),
                List.of(new VueTache("t-1", "Rappeler la pharmacie", "2026-12-12T00:00:00-05:00", "A_FAIRE", null),
                        new VueTache("t-2", "=HYPERLINK(\"x\")", "2026-12-13T00:00:00-05:00", "EN_COURS", "inf.a")));
    }

    private static VueRendezVous rencontreSansUsager() {
        return new VueRendezVous("rv-2", "int-2", "2026-12-15", "10:00", "10:45", "2026-12-15T10:00:00-05:00",
                "2026-12-15T10:45:00-05:00", 45, "ANNULE", "Annulé", new VueEquipe("eq-1", "Secteur Nord"), List.of(),
                null, null, new VueChoix("uuid-service", null), new VueChoix("uuid-mode", null), List.of());
    }

    @Test
    @DisplayName("UTF-8 avec marque d'ordre, point-virgule, CRLF, un en-tête puis une ligne par rendez-vous")
    void forme() {
        String csv = CsvDuReleve.ecrire(releve(visiteDeLouise(), rencontreSansUsager()));

        assertThat(csv).startsWith(CsvDuReleve.MARQUE).endsWith("\r\n");
        List<String> lignes = List.of(csv.substring(1).split("\r\n"));
        assertThat(lignes).hasSize(3);
        assertThat(lignes.get(0)).isEqualTo(String.join(";", CsvDuReleve.COLONNES));
    }

    @Test
    @DisplayName("la visite porte heure, intervenants, adresse et tâches; guillemets RFC 4180 et formule neutralisée")
    void contenu() {
        String ligne = CsvDuReleve.ecrire(releve(visiteDeLouise())).split("\r\n")[1];

        assertThat(ligne).isEqualTo("rv-1;2026-12-12;09:00;09:45;45;PREVU;Secteur Nord;inf.a | inf.b;Julie Tremblay | ;"
                + "u-1;Tremblay;Louise;\"12, rue des Érables; Gaspé (Québec) G4X 1A1\";Gaspé;G4X 1A1;"
                + "\"Sonner \"\"deux fois\"\"\";Domicile;SOINS_INFIRMIERS;Soins infirmiers;En présence;"
                + "\"Rappeler la pharmacie (A_FAIRE, échéance 2026-12-12T00:00:00-05:00) | =HYPERLINK(\"\"x\"\") "
                + "(EN_COURS, échéance 2026-12-13T00:00:00-05:00)\"");
    }

    @Test
    @DisplayName("une rencontre sans usager ni libellé laisse ses cellules vides, sans planter")
    void vides() {
        String ligne = CsvDuReleve.ecrire(releve(rencontreSansUsager())).split("\r\n")[1];

        assertThat(ligne).isEqualTo("rv-2;2026-12-15;10:00;10:45;45;ANNULE;Secteur Nord;;;;;;;;;;;uuid-service;;;");
    }

    @Test
    @DisplayName("chaque cellule qui ouvrirait une formule est préfixée d'une apostrophe")
    void injection() {
        assertThat(CsvDuReleve.cellule("=1+1")).isEqualTo("'=1+1");
        assertThat(CsvDuReleve.cellule("+33")).isEqualTo("'+33");
        assertThat(CsvDuReleve.cellule("-2")).isEqualTo("'-2");
        assertThat(CsvDuReleve.cellule("@SUM(A1)")).isEqualTo("'@SUM(A1)");
        assertThat(CsvDuReleve.cellule("\tx")).isEqualTo("'\tx");
        assertThat(CsvDuReleve.cellule("\rx")).isEqualTo("\"'\rx\"");
        assertThat(CsvDuReleve.cellule("a\nb")).isEqualTo("\"a\nb\"");
        assertThat(CsvDuReleve.cellule("ordinaire")).isEqualTo("ordinaire");
    }
}
