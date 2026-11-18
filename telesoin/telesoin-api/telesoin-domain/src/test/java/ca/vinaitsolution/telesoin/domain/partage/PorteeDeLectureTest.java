package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Portée de lecture (FONC-T01)")
class PorteeDeLectureTest {

    private static final IdentifiantEquipe EST = new IdentifiantEquipe(UUID.randomUUID());
    private static final IdentifiantEquipe OUEST = new IdentifiantEquipe(UUID.randomUUID());

    @Test
    @DisplayName("l'établissement couvre toute donnée, qu'elle ait une équipe responsable ou non")
    void etablissement() {
        PorteeDeLecture portee = PorteeDeLecture.toutLEtablissement();

        assertThat(portee.limiteeAuxEquipes()).isFalse();
        assertThat(portee.couvre(Optional.of(EST))).isTrue();
        assertThat(portee.couvre(Optional.empty())).isTrue();
    }

    @Test
    @DisplayName("à portée d'équipe, seules les données de ses équipes; sans équipe responsable, rien")
    void equipes() {
        PorteeDeLecture portee = PorteeDeLecture.equipes(Set.of(EST));

        assertThat(portee.limiteeAuxEquipes()).isTrue();
        assertThat(portee.couvre(Optional.of(EST))).isTrue();
        assertThat(portee.couvre(Optional.of(OUEST))).isFalse();
        assertThat(portee.couvre(Optional.empty())).isFalse();
        assertThat(PorteeDeLecture.equipes(null).couvre(Optional.of(EST))).isFalse();
    }

    @Test
    @DisplayName("les équipes sont copiées : modifier l'ensemble d'origine ne l'élargit pas")
    void immuable() {
        Set<IdentifiantEquipe> origine = new HashSet<>(Set.of(EST));
        PorteeDeLecture portee = PorteeDeLecture.equipes(origine);
        origine.add(OUEST);

        assertThat(portee.couvre(Optional.of(OUEST))).isFalse();
    }

    @Test
    @DisplayName("une portée d'établissement qui désignerait des équipes est incohérente")
    void incoherente() {
        assertThatThrownBy(() -> new PorteeDeLecture(false, Set.of(EST))).isInstanceOf(RegleMetierViolee.class);
    }
}
