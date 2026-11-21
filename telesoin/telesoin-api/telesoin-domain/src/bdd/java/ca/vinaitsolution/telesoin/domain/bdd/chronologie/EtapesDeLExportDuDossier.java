package ca.vinaitsolution.telesoin.domain.bdd.chronologie;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.chronologie.DossierExporte;
import ca.vinaitsolution.telesoin.domain.chronologie.ElementDeChronologie;
import ca.vinaitsolution.telesoin.domain.chronologie.RaisonDExclusion;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueDuDossier;
import ca.vinaitsolution.telesoin.domain.chronologie.RubriqueExclue;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Étapes de « Dossier exporté, rubriques incluses et exclues avec leur raison » (US-419, CE-01 à CE-05), sur
 * le domaine seul. Instants fixes, à midi UTC du jour cité.
 */
public class EtapesDeLExportDuDossier {

    private final DossierExporte.Assemblage assemblage = DossierExporte.assembler(new DossierExporte.EnTete(
            new DossierExporte.UsagerExporte(new IdentifiantUsager(new UUID(4, 19)), "Tremblay", "Rita",
                    LocalDate.of(1941, 3, 2)), new IdentifiantEtablissement("SQ-CN"), "pilote.essai",
            ZonedDateTime.of(2026, 11, 20, 9, 0, 0, 0, ZoneId.of("America/Toronto"))));
    private int numero;
    private DossierExporte dossier;

    private ElementDeChronologie element(RubriqueDuDossier rubrique, String jour) {
        Instant le = LocalDate.parse(jour).atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC);
        return ElementDeChronologie.de(new ElementDeChronologie.Reference("e-" + ++numero, rubrique),
                new ElementDeChronologie.Contenu("Élément " + numero, null),
                new ElementDeChronologie.Imputation("inf.essai", Optional.empty(), le, le));
    }

    @Etantdonné("une note du {string} et une note du {string}")
    public void deuxNotes(String premier, String second) {
        assemblage.chronologieLue(Set.of(RubriqueDuDossier.NOTE_D_INTERVENTION), List.of(
                element(RubriqueDuDossier.NOTE_D_INTERVENTION, premier),
                element(RubriqueDuDossier.NOTE_D_INTERVENTION, second)));
    }

    @Etantdonné("un problème de santé du {string}")
    public void probleme(String jour) {
        assemblage.chronologieLue(Set.of(RubriqueDuDossier.PROBLEME_DE_SANTE),
                List.of(element(RubriqueDuDossier.PROBLEME_DE_SANTE, jour)));
    }

    @Etantdonné("la rubrique {string} lue sans élément")
    public void lueVide(String rubrique) {
        assemblage.chronologieLue(Set.of(RubriqueDuDossier.valueOf(rubrique)), List.of());
    }

    @Etantdonné("la rubrique {string} exclue pour {string}")
    @Etantdonné("l'historique de la rubrique {string} exclu pour {string}")
    public void exclue(String rubrique, String raison) {
        assemblage.exclure(Set.of(RubriqueDuDossier.valueOf(rubrique)), RaisonDExclusion.valueOf(raison));
    }

    @Quand("le dossier est assemblé")
    public void assembler() {
        dossier = assemblage.dossier();
    }

    @Alors("il inclut dans l'ordre {string}")
    public void inclut(String rubriques) {
        assertThat(dossier.incluses()).extracting(incluse -> incluse.rubrique().name())
                .containsExactly(rubriques.split(",\\s*"));
    }

    @Alors("il n'inclut aucune rubrique")
    public void aucune() {
        assertThat(dossier.incluses()).isEmpty();
    }

    @Alors("la rubrique {string} rend ses éléments du {string}")
    public void elements(String rubrique, String jours) {
        DossierExporte.RubriqueExportee incluse = dossier.incluses().stream()
                .filter(candidate -> candidate.rubrique().name().equals(rubrique)).findFirst().orElseThrow();
        assertThat(incluse.elements()).extracting(element -> element.effetA().atZone(ZoneOffset.UTC).toLocalDate()
                .toString()).containsExactly(Arrays.stream(jours.split(",\\s*")).toArray(String[]::new));
    }

    @Alors("la rubrique {string} est exclue pour {string}")
    public void exclusion(String rubrique, String raison) {
        assertThat(dossier.exclues()).filteredOn(exclue -> exclue.code().equals(rubrique))
                .extracting(RubriqueExclue::raison).containsExactly(RaisonDExclusion.valueOf(raison));
    }
}
