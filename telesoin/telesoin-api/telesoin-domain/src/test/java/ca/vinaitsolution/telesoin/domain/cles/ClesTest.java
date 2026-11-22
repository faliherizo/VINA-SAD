package ca.vinaitsolution.telesoin.domain.cles;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Les valeurs du domaine des clés (ADR-0060) : ce qu'elles exigent, et ce qu'elles ne laissent pas fuir. */
@DisplayName("Clés enveloppées et événements de clé (ADR-0060)")
class ClesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();

    @Test
    @DisplayName("une clé enveloppée copie ses octets, se compare par valeur et ne s'affiche pas")
    void cleEnveloppee() {
        byte[] octets = {1, 2, 3};
        CleEnveloppee cle = new CleEnveloppee("v1", octets);
        octets[0] = 9;
        byte[] lus = cle.octets();
        lus[1] = 9;

        assertThat(cle.octets()).containsExactly(1, 2, 3);
        assertThat(cle).isEqualTo(new CleEnveloppee("v1", new byte[] {1, 2, 3}))
                .hasSameHashCodeAs(new CleEnveloppee("v1", new byte[] {1, 2, 3}))
                .isNotEqualTo(new CleEnveloppee("v2", new byte[] {1, 2, 3}))
                .isNotEqualTo(new CleEnveloppee("v1", new byte[] {1, 2}))
                .isNotEqualTo("v1");
        assertThat(cle.toString()).isEqualTo("CleEnveloppee[v1, 3 octets]");
        assertThatThrownBy(() -> new CleEnveloppee(null, octets)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CleEnveloppee(" ", octets)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CleEnveloppee("v1", null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new CleEnveloppee("v1", new byte[0])).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un événement de clé nomme son établissement, sa nature, son instant, qui et pourquoi")
    void evenement() {
        Instant le = Instant.parse("2027-03-01T15:00:00Z");
        EvenementDeCle evenement = new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.PIVOTEE, "v2",
                "exploitation", le, "  Rotation annuelle ");
        assertThat(evenement.motif()).isEqualTo("Rotation annuelle");
        assertThat(NatureDEvenementDeCle.DETRUITE.libelle()).isEqualTo("Détruite");

        assertThatThrownBy(() -> new EvenementDeCle(null, ICI, NatureDEvenementDeCle.GENEREE, "v", "x", le, "m"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), null, NatureDEvenementDeCle.GENEREE, "v", "x",
                le, "m")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, null, "v", "x", le, "m"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.GENEREE, "v", "x",
                null, "m")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.GENEREE, "v", null,
                le, "m")).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("qui");
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.GENEREE, "v", " ",
                le, "m")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.GENEREE, "v", "x",
                le, null)).isInstanceOf(RegleMetierViolee.class).hasMessageContaining("pourquoi");
        assertThatThrownBy(() -> new EvenementDeCle(UUID.randomUUID(), ICI, NatureDEvenementDeCle.GENEREE, "v", "x",
                le, " ")).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("sans service de clés, l'effacement cryptographique ne fait rien; une clé détruite se dit")
    void aucun() {
        EffacementCryptographique.AUCUN.effacer(ICI, "exploitation");
        assertThat(new CleDetruite("détruite")).hasMessage("détruite");
    }
}
