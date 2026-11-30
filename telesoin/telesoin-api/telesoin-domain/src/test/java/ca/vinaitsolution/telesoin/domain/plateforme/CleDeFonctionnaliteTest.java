package ca.vinaitsolution.telesoin.domain.plateforme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Fonctionnalités retirables d'un module (US-567, ADR-0167)")
class CleDeFonctionnaliteTest {

    private static final CleDeModule COMMUNICATION = new CleDeModule("communication");

    @Test
    @DisplayName("une clé pour l'interface, une clé de réglage pour le schéma du module")
    void cles() {
        CleDeFonctionnalite messagerie = new CleDeFonctionnalite("communication", "messagerieUsager");

        assertThat(messagerie.module()).isEqualTo(COMMUNICATION);
        assertThat(messagerie.valeur()).isEqualTo("communication.messagerieUsager");
        assertThat(messagerie).hasToString("communication.messagerieUsager");
        assertThat(messagerie.reglage()).isEqualTo("fonctionnaliteMessagerieUsager");
        assertThat(messagerie.compareTo(new CleDeFonctionnalite(COMMUNICATION, "appels"))).isPositive();
    }

    @Test
    @DisplayName("refuse un module absent et un nom qui ne ferait pas une clé de réglage")
    void invalides() {
        assertThatThrownBy(() -> new CleDeFonctionnalite((CleDeModule) null, "messagerie"))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("appartient à un module");
        for (String nom : Arrays.asList(null, "", "Messagerie", "messagerie-usager", "a".repeat(42))) {
            assertThatThrownBy(() -> new CleDeFonctionnalite(COMMUNICATION, nom))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("Nom de fonctionnalité invalide");
        }
    }

    @Test
    @DisplayName("seul un réglage « fonctionnalite » suivi d'une majuscule porte une fonctionnalité")
    void duReglage() {
        assertThat(CleDeFonctionnalite.duReglage(COMMUNICATION, ChampDeConfiguration.booleen(
                "fonctionnaliteMessagerieUsager", true)))
                .contains(new CleDeFonctionnalite(COMMUNICATION, "messagerieUsager"));
        for (String autre : List.of("periodeJours", "fonctionnalite", "fonctionnalites")) {
            assertThat(CleDeFonctionnalite.duReglage(COMMUNICATION, ChampDeConfiguration.booleen(autre, false)))
                    .isEmpty();
        }
    }

    @Test
    @DisplayName("le module les déclare : offertes par défaut, et ses autres réglages s'y ajoutent")
    void declarees() {
        DescripteurDeModule module = DescripteurDeModule.declarer("communication", "1", Set.of(),
                        Set.of("communication"), false)
                .avecFonctionnalites("messagerieUsager", "appelsVideo")
                .avecConfiguration(ChampDeConfiguration.entier("periodeJours", 1, 30, 7));

        assertThat(module.fonctionnalites()).extracting(CleDeFonctionnalite::valeur)
                .containsExactly("communication.appelsVideo", "communication.messagerieUsager");
        assertThat(module.configuration().champs()).extracting(ChampDeConfiguration::cle)
                .containsExactly("fonctionnaliteMessagerieUsager", "fonctionnaliteAppelsVideo", "periodeJours");
        assertThat(module.configuration().parDefaut(module.cle()).booleen("fonctionnaliteAppelsVideo")).isTrue();
        assertThat(DescripteurDeModule.declarer("usager", "1", Set.of(), Set.of("usager"), false).fonctionnalites())
                .isEmpty();
    }

    @Test
    @DisplayName("un réglage nommé comme une fonctionnalité est booléen et vrai par défaut")
    void reglageQuiSeFaitPasserPourUneFonctionnalite() {
        DescripteurDeModule module = DescripteurDeModule.declarer("communication", "1", Set.of(),
                Set.of("communication"), false);

        assertThatThrownBy(() -> module.avecConfiguration(ChampDeConfiguration.booleen("fonctionnaliteAppels", false)))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("booléen et vrai par défaut");
        assertThatThrownBy(() -> module.avecConfiguration(
                ChampDeConfiguration.choix("fonctionnaliteAppels", "oui", "oui", "non")))
                .isInstanceOf(RegleMetierViolee.class);
    }

    @Test
    @DisplayName("chaque type de rapport est une fonctionnalité du module des rapports")
    void rapports() {
        assertThat(TypeRapport.DELAIS_DES_DEMANDES.fonctionnalite())
                .isEqualTo(new CleDeFonctionnalite("rapports", "delaisDesDemandes"));
        assertThat(Arrays.stream(TypeRapport.values()).map(type -> type.fonctionnalite().nom()))
                .doesNotHaveDuplicates()
                .allSatisfy(nom -> assertThat(nom).doesNotContain("_"));
    }

    @Test
    @DisplayName("retirée : introuvable comme un module inactif, avec sa propre clé d'erreur")
    void nonOfferte() {
        CleDeFonctionnalite messagerie = new CleDeFonctionnalite(COMMUNICATION, "messagerieUsager");
        FonctionnaliteNonOfferte refus = new FonctionnaliteNonOfferte(messagerie);

        assertThat(refus).isInstanceOf(ModuleInactif.class)
                .hasMessage("Cette fonction (« communication.messagerieUsager ») n'est pas offerte à votre "
                        + "établissement.");
        assertThat(refus.module()).isEqualTo(COMMUNICATION);
        assertThat(refus.fonctionnalite()).isEqualTo(messagerie);
        assertThat(FonctionnaliteNonOfferte.CODE).isEqualTo("erreur.fonctionnalite-indisponible");
    }
}
