package ca.vinaitsolution.telesoin.domain.intervention;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** La dernière note d'intervention reprise par un formulaire (critère 4.4, US-614, ADR-0217). */
@DisplayName("Dernière note d'intervention (US-614)")
class DerniereNoteTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantValeur VISITE = new IdentifiantValeur(UUID.randomUUID());
    private static final Instant HIER = Instant.parse("2026-12-10T14:00:00Z");
    private static final Instant CE_MATIN = Instant.parse("2026-12-11T13:00:00Z");

    private static NoteIntervention note(String resume, Instant realiseeA, Instant consigneeA, UUID rectifiee) {
        return new NoteIntervention(UUID.randomUUID(), USAGER, ICI, VISITE, resume, Duration.ofMinutes(30), null,
                rectifiee, rectifiee == null ? null : "Coquille", "inf.roy", realiseeA, consigneeA);
    }

    @Test
    @DisplayName("la plus récente par l'intervention, non par la consignation")
    void parLIntervention() {
        NoteIntervention ceMatin = note("Pansement refait", CE_MATIN, CE_MATIN.plusSeconds(600), null);
        NoteIntervention hierConsigneeEnRetard = note("Visite d'hier", HIER, CE_MATIN.plusSeconds(3600), null);

        assertThat(DerniereNote.parmi(List.of(hierConsigneeEnRetard, ceMatin))).contains(ceMatin);
    }

    @Test
    @DisplayName("une note rectifiée cède la place à sa rectification, consignée plus tard au même instant")
    void rectification() {
        NoteIntervention originale = note("Pansemnt refait", CE_MATIN, CE_MATIN.plusSeconds(600), null);
        NoteIntervention rectification = note("Pansement refait", CE_MATIN, CE_MATIN.plusSeconds(1200),
                originale.identifiant());

        assertThat(DerniereNote.parmi(List.of(rectification, originale))).contains(rectification);
        assertThat(DerniereNote.parmi(List.of(originale, rectification))).contains(rectification);
    }

    @Test
    @DisplayName("aucune note, aucune dernière note")
    void aucune() {
        assertThat(DerniereNote.parmi(List.of())).isEmpty();
    }
}
