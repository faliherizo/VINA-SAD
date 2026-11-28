package ca.vinaitsolution.telesoin.domain.partage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Preuve d'inscription d'un usager dans l'établissement de la session (C-2026-006)")
class UsagerInscritTest {

    private static final IdentifiantEtablissement B = new IdentifiantEtablissement("ETAB-B");
    private static final ContexteAutorisation SESSION_DE_B = ContexteAutorisation.systeme(B);
    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());

    @Test
    @DisplayName("inscrit : la preuve porte l'usager et l'établissement de la session, pas ceux de la commande")
    void inscrit() {
        UsagerInscrit preuve = UsagerInscrit.exiger(SESSION_DE_B, USAGER, (contexte, usager) ->
                contexte.etablissement().equals(B) && usager.equals(USAGER));

        assertThat(preuve.usager()).isEqualTo(USAGER);
        assertThat(preuve.etablissement()).isEqualTo(B);
    }

    @Test
    @DisplayName("non inscrit dans cet établissement : introuvable (404), jamais interdit")
    void nonInscrit() {
        assertThatThrownBy(() -> UsagerInscrit.exiger(SESSION_DE_B, USAGER, (contexte, usager) -> false))
                .isInstanceOf(UsagerHorsDeLEtablissement.class)
                .isInstanceOf(RessourceIntrouvable.class)
                .hasMessage("Usager introuvable.")
                .satisfies(refus -> assertThat(((RefusMotive) refus).motif())
                        .hasValueSatisfying(motif -> assertThat(motif.cle())
                                .isEqualTo(UsagerHorsDeLEtablissement.CLE)));
    }

    @Test
    @DisplayName("sans usager : refus par défaut, sans interroger le registre")
    void sansUsager() {
        assertThatThrownBy(() -> UsagerInscrit.exiger(SESSION_DE_B, null, (contexte, usager) -> {
            throw new AssertionError("le registre ne doit pas être interrogé");
        })).isInstanceOf(UsagerHorsDeLEtablissement.class);
    }
}
