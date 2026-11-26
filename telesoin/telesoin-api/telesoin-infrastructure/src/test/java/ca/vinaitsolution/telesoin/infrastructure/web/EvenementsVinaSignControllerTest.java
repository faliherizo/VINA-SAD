package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.signature.RecevoirLesEvenementsDeSignature;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.signature.EvenementDeSignatureRecu;
import ca.vinaitsolution.telesoin.domain.signature.IssueDeSignaturePersonnelle.Statut;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.EvenementsVinaSign;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;

@DisplayName("Devis 4.8 — point d'entrée des webhooks de VinaSign (ADR-0126)")
class EvenementsVinaSignControllerTest {

    private final RecevoirLesEvenementsDeSignature recevoir = mock(RecevoirLesEvenementsDeSignature.class);

    @SuppressWarnings("unchecked")
    private EvenementsVinaSignController controleur(EvenementsVinaSign evenements) {
        ObjectProvider<EvenementsVinaSign> fournisseur = mock(ObjectProvider.class);
        when(fournisseur.getIfAvailable()).thenReturn(evenements);
        return new EvenementsVinaSignController(recevoir, fournisseur, Clock.systemUTC());
    }

    private static final EvenementsVinaSign VERIFICATION = new EvenementsVinaSign(List.of("secret"),
            Duration.ofMinutes(5), Clock.systemUTC());

    @Test
    @DisplayName("authentique : l'événement, son enveloppe et l'état annoncé sont reçus; 204")
    void recu() {
        String enveloppe = UUID.randomUUID().toString();
        byte[] corps = ("{\"id\":\"" + UUID.randomUUID() + "\",\"type\":\"signer.declined\",\"data\":{\"envelopeId\":\""
                + enveloppe + "\"}}").getBytes(StandardCharsets.UTF_8);

        var reponse = controleur(VERIFICATION).recevoir(EvenementsVinaSign.signer("secret",
                Instant.now().getEpochSecond(), corps), corps);

        assertThat(reponse.getStatusCode().value()).isEqualTo(204);
        ArgumentCaptor<EvenementDeSignatureRecu> recu = ArgumentCaptor.forClass(EvenementDeSignatureRecu.class);
        verify(recevoir).recevoir(recu.capture());
        assertThat(recu.getValue().enveloppe().identifiant()).isEqualTo(enveloppe);
        assertThat(recu.getValue().annonce()).contains(Statut.REFUSEE);
        assertThat(recu.getValue().fournisseur()).isEqualTo("vinasign");
    }

    @Test
    @DisplayName("mal signé : 401; sans secret configuré : 404; rien n'est reçu")
    void refuse() {
        byte[] corps = "{}".getBytes(StandardCharsets.UTF_8);
        assertThat(controleur(VERIFICATION).recevoir("t=1,v1=" + "0".repeat(64), corps).getStatusCode().value())
                .isEqualTo(401);
        assertThat(controleur(null).recevoir(null, corps).getStatusCode().value()).isEqualTo(404);
        verifyNoInteractions(recevoir);
    }

    @Test
    @DisplayName("corps signé mais illisible : refusé comme saisie invalide")
    void illisible() {
        byte[] corps = "pas du json".getBytes(StandardCharsets.UTF_8);
        String signature = EvenementsVinaSign.signer("secret", Instant.now().getEpochSecond(), corps);
        assertThatThrownBy(() -> controleur(VERIFICATION).recevoir(signature, corps))
                .isInstanceOf(RegleMetierViolee.class);
        verify(recevoir, org.mockito.Mockito.never()).recevoir(any());
    }
}
