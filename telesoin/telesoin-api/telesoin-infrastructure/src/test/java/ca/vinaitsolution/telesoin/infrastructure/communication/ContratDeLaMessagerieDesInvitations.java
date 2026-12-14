package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.PartDeLInvitation;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link MessagerieDesInvitations} (US-644), joué contre chaque implémentation : même canal à
 * distance, même refus quand rien n'est configuré, même erreur typée quand le transport échoue, sans jamais citer le
 * destinataire; une part par message, et jamais le code par courriel. C'est ce qui garantit qu'on remplace le
 * simulateur de textos par le fournisseur de l'organisme sans rien changer d'autre.
 */
public interface ContratDeLaMessagerieDesInvitations {

    String DESTINATAIRE_COURRIEL = "rita.tremblay@exemple.invalid";
    String DESTINATAIRE_TEXTO = "+1 418 555-0142";
    String LIEN = "https://telesoin.demonstration.invalid/activation#jeton=Q2hhcHRlcl82NDQ";
    String CODE = "K7PQ3MZD";

    /** L'implémentation, dans l'état que l'essai fixe : disponible ou non. */
    MessagerieDesInvitations messagerie();

    /** Vrai si cette configuration a un fournisseur. */
    boolean configuree();

    /** Fait tomber le transport en panne; sans effet sur une implémentation sans transport. */
    void tomberEnPanne();

    /** Ce que le transport a reçu, en texte lisible. */
    List<String> remis();

    private String destinataire() {
        return messagerie().canal() == CanalDeRemise.COURRIEL ? DESTINATAIRE_COURRIEL : DESTINATAIRE_TEXTO;
    }

    private MessageDInvitation message(PartDeLInvitation part, String valeur) {
        return new MessageDInvitation(destinataire(), LangueDeLInvitation.FRANCAIS, part, valeur, Optional.empty());
    }

    @Test
    @DisplayName("contrat : le canal servi est à distance, et ne varie pas")
    default void canal() {
        assertThat(messagerie().canal().estADistance()).isTrue();
        assertThat(messagerie().canal()).isEqualTo(messagerie().canal());
    }

    @Test
    @DisplayName("contrat : la disponibilité dit si un fournisseur est configuré")
    default void disponibilite() {
        assertThat(messagerie().estDisponible()).isEqualTo(configuree());
    }

    @Test
    @DisplayName("contrat : sans fournisseur, rien n'est tenté et le refus est typé")
    default void indisponible() {
        assumeTrue(!configuree());

        assertThatThrownBy(() -> messagerie().remettre(message(PartDeLInvitation.LIEN, LIEN)))
                .isInstanceOf(CanalDeRemiseIndisponible.class);
        assertThat(remis()).isEmpty();
    }

    @Test
    @DisplayName("contrat : le lien part seul, complet, sans le code")
    default void lien() {
        assumeTrue(configuree());

        messagerie().remettre(message(PartDeLInvitation.LIEN, LIEN));

        assertThat(remis()).singleElement().satisfies(texte -> assertThat(texte).contains(LIEN)
                .doesNotContain(CODE).contains("VINA"));
    }

    @Test
    @DisplayName("contrat : le code ne part jamais par courriel; par texto, il part seul")
    default void code() {
        assumeTrue(configuree());

        if (messagerie().canal() == CanalDeRemise.COURRIEL) {
            assertThatThrownBy(() -> messagerie().remettre(message(PartDeLInvitation.CODE, CODE)))
                    .isInstanceOf(IllegalArgumentException.class);
            assertThat(remis()).isEmpty();
            return;
        }
        messagerie().remettre(message(PartDeLInvitation.CODE, CODE));
        assertThat(remis()).singleElement().satisfies(texte -> assertThat(texte).contains(CODE).doesNotContain(LIEN));
    }

    @Test
    @DisplayName("contrat : un transport en panne lève une erreur typée qui ne cite pas le destinataire")
    default void panne() {
        assumeTrue(configuree());
        tomberEnPanne();

        assertThatThrownBy(() -> messagerie().remettre(message(PartDeLInvitation.LIEN, LIEN)))
                .isInstanceOf(RemiseNonAboutie.class)
                .satisfies(refus -> assertThat(refus.getMessage()).doesNotContain(destinataire(), "rita"));
    }
}
