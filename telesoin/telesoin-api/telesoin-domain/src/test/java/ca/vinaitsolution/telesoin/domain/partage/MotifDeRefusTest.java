package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le motif traduisible d'un refus du domaine (critère 1.2, ADR-0123).
 *
 * <p>Ce qui est protégé : le texte français d'un refus passé aux clés reste celui que le domaine composait par
 * concaténation — des essais et des écrans le lisent mot pour mot —, et un gabarit ne peut pas citer une donnée
 * que le refus ne fournit pas, ni en oublier une : la traduction afficherait des accolades ou perdrait la donnée.
 */
@DisplayName("Motif de refus traduisible")
class MotifDeRefusTest {

    @Test
    @DisplayName("le français cite chaque donnée comme la concaténation le faisait : texte, entier, jour ISO")
    void francaisCommeLaConcatenation() {
        MotifDeRefus motif = MotifDeRefus.de("refus.domaine.essai.limite",
                "{{code}} : {{maximum}} au plus, avant le {{jour}}.",
                ParametreDeRefus.texte("code", "AB-1"), ParametreDeRefus.nombre("maximum", 1500),
                ParametreDeRefus.jour("jour", LocalDate.of(2026, 11, 25)));

        assertThat(motif.enFrancais()).isEqualTo("AB-1 : 1500 au plus, avant le 2026-11-25.");
        assertThat(ParametreDeRefus.texte("code", null).enFrancais()).isEqualTo("null");
    }

    @Test
    @DisplayName("un gabarit traduit reçoit les données mises en forme par l'appelant; un nom inconnu reste tel quel")
    void gabaritTraduit() {
        MotifDeRefus motif = MotifDeRefus.de("refus.domaine.essai.limite", "{{maximum}} au plus.",
                ParametreDeRefus.nombre("maximum", 1500));

        assertThat(motif.rediger("At most {{ maximum }} ($1), not {{autre}}.", parametre -> "1,500"))
                .isEqualTo("At most 1,500 ($1), not {{autre}}.");
    }

    @Test
    @DisplayName("les données fournies sont exactement celles que le gabarit cite, chacune une fois")
    void donneesDuGabarit() {
        assertThatThrownBy(() -> MotifDeRefus.de("refus.domaine.essai.x", "{{a}}."))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("refus.domaine.essai.x");
        assertThatThrownBy(() -> MotifDeRefus.de("refus.domaine.essai.x", "Rien.", ParametreDeRefus.nombre("a", 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MotifDeRefus.de("refus.domaine.essai.x", "{{a}}.",
                ParametreDeRefus.nombre("a", 1), ParametreDeRefus.nombre("a", 2)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("la clé a la forme refus.<couche>.<module>.<sujet>, 160 caractères au plus; le gabarit est exigé")
    void formeDeLaCle() {
        assertThatThrownBy(() -> MotifDeRefus.de("domaine.essai.x", "Texte."))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MotifDeRefus.de("refus.essai", "Texte.")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MotifDeRefus.de(null, "Texte.")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MotifDeRefus.de("refus.domaine." + "x".repeat(150), "Texte."))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> MotifDeRefus.de("refus.domaine.essai.x", null)).isInstanceOf(NullPointerException.class);
        assertThat(new MotifDeRefus("refus.domaine.essai.x", "Texte.", List.of()).parametres()).isEmpty();
    }

    @Test
    @DisplayName("un paramètre porte un nom d'interpolation valide, et un jour est connu")
    void parametres() {
        assertThatThrownBy(() -> ParametreDeRefus.texte("1a", "x")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParametreDeRefus.nombre(null, 1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ParametreDeRefus.jour("jour", null)).isInstanceOf(NullPointerException.class);
        assertThat(ParametreDeRefus.nombre("n", 3).nom()).isEqualTo("n");
    }

    @Test
    @DisplayName("US-604 : des refus cités par un autre se suivent en français, séparés d'une espace, chacun avec sa clé")
    void refusCites() {
        MotifDeRefus premier = MotifDeRefus.de("refus.domaine.essai.a", "« {{q}} » manque.", ParametreDeRefus.texte("q", "A"));
        MotifDeRefus second = MotifDeRefus.de("refus.domaine.essai.b", "Rien d'autre.");
        List<MotifDeRefus> cites = new java.util.ArrayList<>(List.of(premier, second));
        ParametreDeRefus.Motifs motifs = (ParametreDeRefus.Motifs) ParametreDeRefus.motifs("detail", cites);
        cites.clear();

        assertThat(motifs.enFrancais()).isEqualTo("« A » manque. Rien d'autre.");
        assertThat(motifs.motifs()).as("copie défensive").containsExactly(premier, second);
        assertThat(ParametreDeRefus.motif("detail", second).enFrancais()).isEqualTo("Rien d'autre.");
        assertThat(ParametreDeRefus.motifs("detail", List.of()).enFrancais()).isEmpty();
        assertThatThrownBy(() -> ParametreDeRefus.motif("1x", premier)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new RegleMetierViolee("refus.domaine.essai.c", "Cadre : {{detail}}", motifs))
                .hasMessage("Cadre : « A » manque. Rien d'autre.");
    }

    @Test
    @DisplayName("les trois refus de base gardent le français pour message, avec ou sans motif")
    void refusDeBase() {
        List<RuntimeException> motives = List.of(
                new RegleMetierViolee("refus.domaine.essai.x", "{{n}} de trop.", ParametreDeRefus.nombre("n", 2)),
                new AccesRefuse("refus.domaine.essai.x", "{{n}} de trop.", ParametreDeRefus.nombre("n", 2)),
                new RessourceIntrouvable("refus.domaine.essai.x", "{{n}} de trop.", ParametreDeRefus.nombre("n", 2)));
        motives.forEach(refus -> {
            assertThat(refus).hasMessage("2 de trop.");
            assertThat(((RefusMotive) refus).motif()).map(MotifDeRefus::cle).contains("refus.domaine.essai.x");
        });

        assertThat(new RegleMetierViolee("Seulement français.").motif()).isEmpty();
        assertThat(new AccesRefuse("Seulement français.").motif()).isEmpty();
        assertThat(new RessourceIntrouvable("Seulement français.")).hasMessage("Seulement français.")
                .extracting(RessourceIntrouvable::motif).isEqualTo(java.util.Optional.empty());
    }
}
