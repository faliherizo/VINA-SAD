package ca.vinaitsolution.telesoin.domain.organisation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critères 1.2, 1.3 et 12.1 du Devis — la structure se désactive sans se supprimer, et une unité se
 * qualifie (type, services) sans valeur inventée pour celles qui existaient avant.
 */
@DisplayName("Structure SAD : territoires, unités, ports d'attache")
class StructureSadTest {

    private static final IdentifiantEtablissement GASPESIE = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantValeur CLSC = new IdentifiantValeur(UUID.randomUUID());
    private static final IdentifiantValeur SOINS = new IdentifiantValeur(UUID.randomUUID());

    @Test
    @DisplayName("un territoire déclaré est actif; il se renomme, se désactive et se réactive sans changer de code")
    void territoire() {
        Territoire cote = new Territoire("cote-de-gaspe", GASPESIE, "La Côte-de-Gaspé");

        assertThat(cote.actif()).isTrue();
        assertThat(cote.renomme(" RLS de La Côte-de-Gaspé ").libelle()).isEqualTo("RLS de La Côte-de-Gaspé");
        Territoire ferme = cote.desactive();
        assertThat(ferme.actif()).isFalse();
        assertThat(ferme.renomme("Autre").actif()).as("renommer ne réactive pas").isFalse();
        assertThat(ferme.reactive()).isEqualTo(cote);
    }

    @Test
    @DisplayName("une unité existante n'a ni type ni service; on la décrit sans toucher à son code ni à son état")
    void unite() {
        PointDeService chandler = new PointDeService("unite-rocher-1", GASPESIE, "rocher-perce", "Unité Rocher-Percé 1", null);

        assertThat(chandler.type()).isEmpty();
        assertThat(chandler.services()).isEmpty();
        assertThat(chandler.actif()).isTrue();
        PointDeService decrite = chandler.desactive().decrite("Unité Rocher-Percé 1", "1 rue", Optional.of(CLSC), Set.of(SOINS));
        assertThat(decrite.code()).isEqualTo("UNITE-ROCHER-1");
        assertThat(decrite.type()).contains(CLSC);
        assertThat(decrite.services()).containsExactly(SOINS);
        assertThat(decrite.actif()).isFalse();
        assertThat(decrite.reactive().actif()).isTrue();
    }

    @Test
    @DisplayName("un type ou des services absents se lisent vides, jamais nuls")
    void videsPlutotQueNuls() {
        PointDeService unite = new PointDeService("A", GASPESIE, "T", "A", null, null, null, true);

        assertThat(unite.type()).isEmpty();
        assertThat(unite.services()).isEmpty();
    }

    @Test
    @DisplayName("un port d'attache nomme son établissement, son intervenant et son unité")
    void portDAttache() {
        assertThat(new PortDAttache(GASPESIE, " intervenante.a ", "unite-rocher-1"))
                .isEqualTo(new PortDAttache(GASPESIE, "intervenante.a", "UNITE-ROCHER-1"));
        assertThatThrownBy(() -> new PortDAttache(null, "a", "b")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PortDAttache(GASPESIE, " ", "b")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PortDAttache(GASPESIE, null, "b")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PortDAttache(GASPESIE, "a", " ")).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new PortDAttache(GASPESIE, "a", null)).isInstanceOf(RegleMetierViolee.class);
    }
}
