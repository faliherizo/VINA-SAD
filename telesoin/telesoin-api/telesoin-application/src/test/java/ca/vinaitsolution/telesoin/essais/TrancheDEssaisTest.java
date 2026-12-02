package ca.vinaitsolution.telesoin.essais;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.platform.engine.TestDescriptor;
import org.junit.platform.engine.UniqueId;
import org.junit.platform.engine.support.descriptor.AbstractTestDescriptor;
import org.junit.platform.engine.support.descriptor.ClassSource;
import org.junit.platform.engine.support.descriptor.ClasspathResourceSource;
import org.junit.platform.engine.support.descriptor.MethodSource;

@DisplayName("Tranches d'essais de la chaîne de livraison (ADR-0183)")
class TrancheDEssaisTest {

    private static final List<String> CLASSES = List.of("ca.exemple.UnTest", "ca.exemple.DeuxTest",
            "ca.exemple.persistance.TroisSurPostgresTest", "ca.exemple.QuatreTest", "ca.exemple.CinqTest",
            "ca.exemple.SixTest", "ca.exemple.SeptTest");

    private static TestDescriptor descripteur(org.junit.platform.engine.TestSource source) {
        return new AbstractTestDescriptor(UniqueId.forEngine("essai"), "essai", source) {
            @Override
            public Type getType() {
                return Type.TEST;
            }
        };
    }

    private static boolean retenue(TrancheDEssais tranche, String classe) {
        return tranche.apply(descripteur(ClassSource.from(classe))).included();
    }

    @Test
    @DisplayName("chaque classe appartient à exactement une tranche : aucune n'est perdue ni doublée")
    void partition() {
        for (String classe : CLASSES) {
            long tranches = IntStream.rangeClosed(1, 3)
                    .filter(rang -> retenue(new TrancheDEssais(String.valueOf(rang), "3"), classe)).count();
            assertThat(tranches).as(classe).isEqualTo(1);
        }
    }

    @Test
    @DisplayName("une méthode et une classe imbriquée suivent leur classe")
    void methodesEtImbriquees() {
        String classe = "ca.exemple.persistance.TroisSurPostgresTest";
        int sienne = TrancheDEssais.trancheDe(classe, 3);
        TrancheDEssais tranche = new TrancheDEssais(String.valueOf(sienne), "3");
        TrancheDEssais autre = new TrancheDEssais(String.valueOf(sienne % 3 + 1), "3");

        assertThat(tranche.apply(descripteur(MethodSource.from(classe, "essai"))).included()).isTrue();
        assertThat(autre.apply(descripteur(MethodSource.from(classe, "essai"))).excluded()).isTrue();
        assertThat(TrancheDEssais.trancheDe(classe + "$Imbriquee", 3)).isEqualTo(sienne);
    }

    @Test
    @DisplayName("sans réglage, tout est retenu; un nœud sans classe laisse décider ses enfants")
    void sansReglage() {
        assertThat(retenue(new TrancheDEssais(null, null), "ca.exemple.UnTest")).isTrue();
        assertThat(retenue(new TrancheDEssais(" ", ""), "ca.exemple.UnTest")).isTrue();
        assertThat(new TrancheDEssais("2", "3").apply(descripteur(ClasspathResourceSource.from("bdd/x.feature")))
                .included()).isTrue();
        assertThat(new TrancheDEssais("2", "3").apply(descripteur(null)).included()).isTrue();
        assertThat(retenue(new TrancheDEssais("1", "1"), "ca.exemple.UnTest")).isTrue();
    }

    @Test
    @DisplayName("une répartition incohérente est refusée, plutôt que de tout exécuter dans chaque tranche")
    void refus() {
        assertThatThrownBy(() -> new TrancheDEssais("1", null)).hasMessageContaining("vont ensemble");
        assertThatThrownBy(() -> new TrancheDEssais(null, "3")).hasMessageContaining("vont ensemble");
        assertThatThrownBy(() -> new TrancheDEssais("4", "3")).hasMessageContaining("Tranche 4 sur 3");
        assertThatThrownBy(() -> new TrancheDEssais("0", "3")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new TrancheDEssais("1", "0")).isInstanceOf(IllegalArgumentException.class);
    }
}
