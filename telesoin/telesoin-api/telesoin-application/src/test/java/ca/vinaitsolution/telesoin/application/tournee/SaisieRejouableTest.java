package ca.vinaitsolution.telesoin.application.tournee;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.9 (ADR-0084) : la saisie d'un conflit se garde sous une forme qui se rejoue, champ pour champ. */
@DisplayName("Saisie rejouable d'un conflit de terrain (critère 6.9)")
class SaisieRejouableTest {

    private static final Instant SAISIE = Instant.parse("2027-03-01T14:00:00Z");

    private static OperationDeTerrain operation(NatureDOperation nature) {
        return new OperationDeTerrain(UUID.randomUUID(), nature, UUID.randomUUID(), 0, SAISIE);
    }

    @Test
    @DisplayName("une confirmation se relit telle quelle, accents, signes et champs absents compris")
    void confirmation() {
        OperationDeTerrain operation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);
        SaisieDeConfirmation complete = new SaisieDeConfirmation(UUID.randomUUID(), LocalDateTime.of(2027, 3, 1, 9, 0),
                LocalDateTime.of(2027, 3, 1, 9, 50), 50, UUID.randomUUID(), "Absent & « fâché » = 100 %");
        SaisieDeConfirmation partielle = new SaisieDeConfirmation(UUID.randomUUID(), null, null, null, null, null);

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, complete, null)));
        String forme = SaisieRejouable.encoder(new CommandeDeSaisie(operation, partielle, null));

        assertThat(relue.confirmation()).isEqualTo(complete);
        assertThat(relue.note()).isNull();
        assertThat(forme).startsWith("statut=").doesNotContain("&");
        assertThat(SaisieRejouable.decoder(operation, forme).confirmation()).isEqualTo(partielle);
    }

    @Test
    @DisplayName("une note se relit telle quelle")
    void note() {
        OperationDeTerrain operation = operation(NatureDOperation.NOTE_D_INTERVENTION);
        SaisieDeNote note = new SaisieDeNote(UUID.randomUUID(), "Bain donné; peau intacte.\nÀ revoir.", 45,
                SAISIE.minusSeconds(600));

        CommandeDeSaisie relue = SaisieRejouable.decoder(operation,
                SaisieRejouable.encoder(new CommandeDeSaisie(operation, null, note)));

        assertThat(relue.note()).isEqualTo(note);
        assertThat(relue.operation()).isEqualTo(operation);
    }

    @Test
    @DisplayName("une forme illisible se refuse : la saisie ne peut alors qu'être écartée")
    void illisible() {
        OperationDeTerrain note = operation(NatureDOperation.NOTE_D_INTERVENTION);
        OperationDeTerrain confirmation = operation(NatureDOperation.CONFIRMATION_DE_SERVICE);

        assertThatThrownBy(() -> SaisieRejouable.decoder(note, "resume=x")).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("écartée");
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, "statut=pas-un-uuid"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, "sans-egal"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> SaisieRejouable.decoder(confirmation, null)).isInstanceOf(RegleMetierViolee.class);
    }
}
