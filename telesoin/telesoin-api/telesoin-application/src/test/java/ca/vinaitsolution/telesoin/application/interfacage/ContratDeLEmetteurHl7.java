package ca.vinaitsolution.telesoin.application.interfacage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.interfacage.EmetteurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.InterrogationQbp;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.SegmentHl7;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le contrat du port {@link EmetteurHl7} (ADR-0066, ADR-0111, US-651), joué contre l'émetteur MLLP — vers un
 * récepteur d'essai et vers VINA Index patient en conteneur — et contre l'index patient simulé des essais de
 * l'application : le message émis reçoit une réponse HL7 qui l'accuse par son identifiant de contrôle; un destinataire
 * qui ne répond pas lève une erreur, jamais une réponse vide.
 */
public abstract class ContratDeLEmetteurHl7 {

    /** L'émetteur, vers un destinataire qui répond. */
    protected abstract EmetteurHl7 emetteur();

    /** Le même émetteur, vers un destinataire qui ne répond pas. */
    protected abstract EmetteurHl7 emetteurSansReponse();

    private static String interrogation() {
        return new InterrogationQbp("Q-CONTRAT-651", "CN", new InterrogationQbp.Criteres(Optional.of("COTM60071513"),
                Optional.empty(), "", "", Optional.empty())).composer(Instant.parse("2027-03-01T15:00:00Z"),
                ZoneId.of("America/Toronto"));
    }

    @Test
    @DisplayName("contrat : la réponse est un message HL7 qui accuse l'envoi par son identifiant de contrôle")
    void accuse() {
        String requete = interrogation();

        MessageHl7 reponse = MessageHl7.analyser(emetteur().envoyer(requete));

        SegmentHl7 accuse = reponse.exiger("MSA");
        assertThat(accuse.champ(1)).isIn("AA", "AE", "AR", "CA", "CE", "CR");
        assertThat(accuse.champ(2)).isEqualTo(MessageHl7.analyser(requete).identifiantDeControle().orElseThrow());
    }

    @Test
    @DisplayName("contrat : un destinataire qui ne répond pas lève une erreur, jamais une réponse vide")
    void sansReponse() {
        assertThatThrownBy(() -> emetteurSansReponse().envoyer(interrogation()))
                .isInstanceOf(IllegalStateException.class);
    }
}
