package ca.vinaitsolution.telesoin.domain.evaluation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * L'identifiant pseudonymisé remis à l'équipe d'évaluation.
 *
 * <p>Deux propriétés font tout : le condensat doit être <strong>stable dans le temps</strong>, sans
 * quoi la même personne porterait deux pseudonymes d'une extraction à l'autre et l'analyse
 * longitudinale deviendrait impossible ; et le sel doit être assez long, faute de quoi le condensat
 * se renverse par force brute sur l'espace des identifiants — la pseudonymisation ne protégerait
 * alors rien.
 */
@DisplayName("Pseudonyme d'évaluation")
class PseudonymeTest {

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final String SEL = "sel-de-deploiement-assez-long";

    @Test
    @DisplayName("il ne peut pas être vide")
    void pseudonymeVide() {
        assertThatThrownBy(() -> new Pseudonyme(null)).isInstanceOf(RegleMetierViolee.class);
        assertThatThrownBy(() -> new Pseudonyme("   ")).isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("un sel absent ou trop court est refusé : il rendrait le condensat réversible")
    void selTropCourt() {
        assertThatThrownBy(() -> Pseudonyme.de(USAGER, null))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("16");
        assertThatThrownBy(() -> Pseudonyme.de(USAGER, "quinze-caract"))
                .isInstanceOf(RegleMetierViolee.class);
        assertThat(Pseudonyme.de(USAGER, "seize-caracteres").valeur()).hasSize(16);
    }

    @Test
    @DisplayName("le condensat est stable : deux extractions successives se recoupent")
    void condensatStable() {
        /*
         * C'est la propriété qui rend l'analyse longitudinale possible. Un sel tiré au démarrage
         * la détruirait sans qu'aucun test d'extraction ne s'en aperçoive — chaque fichier serait
         * cohérent avec lui-même, et incomparable au précédent.
         */
        assertThat(Pseudonyme.de(USAGER, SEL)).isEqualTo(Pseudonyme.de(USAGER, SEL));
        assertThat(Pseudonyme.de(USAGER, SEL).toString())
                .isEqualTo(Pseudonyme.de(USAGER, SEL).valeur());
    }

    @Test
    @DisplayName("deux usagers, ou deux sels, donnent des pseudonymes distincts")
    void condensatDistinct() {
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());

        assertThat(Pseudonyme.de(USAGER, SEL)).isNotEqualTo(Pseudonyme.de(autre, SEL));
        assertThat(Pseudonyme.de(USAGER, SEL))
                .as("changer de sel change tous les pseudonymes : c'est un secret de déploiement")
                .isNotEqualTo(Pseudonyme.de(USAGER, SEL + "-autre"));
    }

    @Test
    @DisplayName("un algorithme absent est signalé, non silencieusement contourné")
    void algorithmeAbsent() {
        /*
         * SHA-256 est exigé de toute plateforme Java conforme : ce rattrapage ne se déclenchera
         * jamais en service. Il est déclaré par MessageDigest et ne peut être retiré ; l'éprouver
         * garantit au moins qu'il annonce l'algorithme fautif plutôt que de fabriquer un
         * pseudonyme d'un autre procédé — ce qui rendrait deux extractions incomparables sans que
         * rien ne le signale.
         */
        assertThatThrownBy(() -> Pseudonyme.condenser("SHA-INEXISTANT", "quoi que ce soit"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SHA-INEXISTANT")
                .hasCauseInstanceOf(NoSuchAlgorithmException.class);
    }
}
