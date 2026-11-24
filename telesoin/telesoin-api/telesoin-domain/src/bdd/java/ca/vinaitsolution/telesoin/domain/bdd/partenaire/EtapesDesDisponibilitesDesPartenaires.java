package ca.vinaitsolution.telesoin.domain.bdd.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partenaire.DisponibiliteDuPartenaire;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Étapes des disponibilités déclarées par les partenaires (critère 8.4, US-431, ADR-0077). */
public class EtapesDesDisponibilitesDesPartenaires {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-CN");
    private static final UUID EESAD = new UUID(84, 1);

    private final List<DisponibiliteDuPartenaire> declarees = new ArrayList<>();
    private Instant le = Instant.parse("2026-10-30T15:00:00Z");
    private RegleMetierViolee refus;

    private void declarer(int places, String du, String au) {
        declarees.add(new DisponibiliteDuPartenaire(UUID.randomUUID(), ICI, EESAD, LocalDate.parse(du),
                LocalDate.parse(au), places, null, "julie", le));
        le = le.plusSeconds(3600);
    }

    @Etantdonné("une disponibilité de {int} places du {string} au {string}")
    @Etantdonné("plus tard une disponibilité de {int} places du {string} au {string}")
    public void disponibilite(int places, String du, String au) {
        declarer(places, du, au);
    }

    @Quand("une disponibilité de {int} places du {string} au {string} est déclarée")
    public void declarerUneDisponibilite(int places, String du, String au) {
        try {
            declarer(places, du, au);
        } catch (RegleMetierViolee violee) {
            refus = violee;
        }
    }

    @Alors("le {string}, la disponibilité est de {int} places")
    public void places(String jour, int places) {
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LocalDate.parse(jour)))
                .map(DisponibiliteDuPartenaire::places).contains(places);
    }

    @Alors("le {string}, aucune disponibilité ne fait foi")
    public void aucune(String jour) {
        assertThat(DisponibiliteDuPartenaire.enVigueurLe(declarees, LocalDate.parse(jour))).isEmpty();
    }

    @Alors("la déclaration est refusée")
    public void refusee() {
        assertThat(refus).isNotNull().hasMessageContaining("premier au dernier jour");
    }
}
