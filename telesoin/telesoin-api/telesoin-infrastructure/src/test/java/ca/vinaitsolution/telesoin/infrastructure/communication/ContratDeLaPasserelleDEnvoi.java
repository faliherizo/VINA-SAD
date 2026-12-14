package ca.vinaitsolution.telesoin.infrastructure.communication;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.communication.EnvoiNotification;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi.ResultatEnvoi;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link PasserelleDEnvoi} (ADR-0059, US-651), joué contre chaque passerelle : relais d'essai en
 * mémoire et Mailpit, la boîte de la démonstration. Ce qu'il fixe vaut pour toute passerelle à venir (texto,
 * téléphonie) : la disponibilité dit si un transport est configuré; le message part tel quel, au destinataire, sous un
 * sujet qui n'en dit rien; une adresse absente ou un transport en panne donnent un échec nommé, jamais une exception.
 */
public abstract class ContratDeLaPasserelleDEnvoi {

    protected static final String MESSAGE = "Votre mesure n'a pas encore été reçue.";

    /** La passerelle, son transport configuré. */
    protected abstract PasserelleDEnvoi passerelle();

    /** La même passerelle, sans transport ni expéditeur. */
    protected abstract PasserelleDEnvoi passerelleNonConfiguree();

    /** Une adresse valide pour le canal de la passerelle. */
    protected abstract String destinataire();

    /** Fait tomber le transport en panne. */
    protected abstract void tomberEnPanne();

    /** Ce que le transport a reçu : sujet, saut de ligne, texte. */
    protected abstract List<String> remis();

    /** À qui le transport a remis, dans l'ordre. */
    protected abstract List<String> destinataires();

    private EnvoiNotification envoi(String destinataire) {
        return new EnvoiNotification(UUID.randomUUID(), IdentifiantUsager.de("11111111-1111-4111-8111-111111111111"),
                IdentifiantEtablissement.capitaleNationale(), passerelle().canal(), destinataire, MESSAGE, false,
                Instant.parse("2027-11-15T17:00:00Z"), false);
    }

    @Test
    @DisplayName("contrat : disponible seulement avec son transport; le canal ne varie pas")
    void disponibilite() {
        assertThat(passerelle().estDisponible()).isTrue();
        assertThat(passerelleNonConfiguree().estDisponible()).isFalse();
        assertThat(passerelle().canal()).isNotNull().isEqualTo(passerelleNonConfiguree().canal());
    }

    @Test
    @DisplayName("contrat : le message arrive au destinataire, sous un sujet qui n'en dit rien")
    void remise() {
        ResultatEnvoi resultat = passerelle().envoyer(envoi(destinataire()));

        assertThat(resultat).isEqualTo(ResultatEnvoi.aboutit());
        assertThat(destinataires()).containsExactly(destinataire());
        assertThat(remis()).singleElement().satisfies(texte -> {
            assertThat(texte.lines().findFirst().orElseThrow()).doesNotContain("mesure");
            assertThat(texte).contains(MESSAGE).contains("VINA");
        });
    }

    @Test
    @DisplayName("contrat : sans adresse au dossier, l'échec est nommé et rien n'est tenté")
    void sansAdresse() {
        ResultatEnvoi resultat = passerelle().envoyer(envoi(" "));

        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).isNotBlank();
        assertThat(remis()).isEmpty();
    }

    @Test
    @DisplayName("contrat : un transport en panne donne un échec nommé, sans exception")
    void panne() {
        tomberEnPanne();

        ResultatEnvoi resultat = passerelle().envoyer(envoi(destinataire()));

        assertThat(resultat.remis()).isFalse();
        assertThat(resultat.motifDEchec()).isNotBlank();
        assertThat(remis()).isEmpty();
    }
}
