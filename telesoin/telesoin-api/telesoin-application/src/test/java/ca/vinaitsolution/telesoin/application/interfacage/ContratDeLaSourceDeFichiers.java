package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.SourceDeFichiers;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link SourceDeFichiers} (critère 19.8, ADR-0112, US-651), joué contre la source SFTP sur un
 * serveur embarqué et contre le dépôt en mémoire des essais de l'application : les lots déposés se reçoivent dans
 * l'ordre de leur nom, se lisent entiers, sortent de la liste une fois classés; un lot absent est refusé, jamais tu.
 */
public abstract class ContratDeLaSourceDeFichiers {

    /** La source, sur un répertoire de dépôt vide. */
    protected abstract SourceDeFichiers source();

    /** Dépose un lot comme le ferait le système d'origine. */
    protected abstract void deposer(String nom, byte[] contenu);

    private void deposer(String nom, String contenu) {
        deposer(nom, contenu.getBytes(StandardCharsets.UTF_8));
    }

    @Test
    @DisplayName("contrat : les lots déposés sont à recevoir, dans l'ordre de leur nom")
    void aRecevoirDansLOrdre() {
        deposer("L-2.tsi", "deux");
        deposer("L-1.tsi", "un");

        assertThat(source().aRecevoir()).containsExactly("L-1.tsi", "L-2.tsi");
    }

    @Test
    @DisplayName("contrat : un lot se lit entier, octet pour octet")
    void lectureEntiere() {
        deposer("L-1.tsi", "EN|TSI1|é\n");

        assertThat(new String(source().lire("L-1.tsi"), StandardCharsets.UTF_8)).isEqualTo("EN|TSI1|é\n");
    }

    @Test
    @DisplayName("contrat : un lot classé n'est plus à recevoir; les autres restent")
    void classement() {
        deposer("L-1.tsi", "un");
        deposer("L-2.tsi", "deux");

        source().classer("L-1.tsi");

        assertThat(source().aRecevoir()).containsExactly("L-2.tsi");
    }

    @Test
    @DisplayName("contrat : lire un lot absent est refusé, jamais rendu vide")
    void lotAbsent() {
        assertThatThrownBy(() -> source().lire("absent.tsi")).isInstanceOf(IllegalStateException.class);
    }
}
