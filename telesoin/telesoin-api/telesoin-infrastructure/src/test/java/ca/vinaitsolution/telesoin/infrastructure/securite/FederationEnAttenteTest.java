package ca.vinaitsolution.telesoin.infrastructure.securite;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.Instant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * La connexion institutionnelle qui attend son second facteur local survit à une session conservée par le conteneur :
 * l'établissement et l'échéance de revalidation reviennent intacts.
 */
@DisplayName("Fédération en attente du second facteur, conservée en session")
class FederationEnAttenteTest {

    @Test
    @DisplayName("sérialisée puis relue : même établissement, même échéance")
    void conservee() throws Exception {
        var attente = new EtablirLaSessionHttp.FederationEnAttente("SQ-CN", Instant.parse("2026-11-18T22:00:00Z"));
        ByteArrayOutputStream octets = new ByteArrayOutputStream();
        try (ObjectOutputStream ecriture = new ObjectOutputStream(octets)) {
            ecriture.writeObject(attente);
        }
        try (ObjectInputStream lecture = new ObjectInputStream(new ByteArrayInputStream(octets.toByteArray()))) {
            Object relue = lecture.readObject();
            assertThat(relue).isEqualTo(attente);
            assertThat(((EtablirLaSessionHttp.FederationEnAttente) relue).etablissement()).isEqualTo("SQ-CN");
            assertThat(((EtablirLaSessionHttp.FederationEnAttente) relue).valableJusqua())
                    .isEqualTo(Instant.parse("2026-11-18T22:00:00Z"));
        }
    }
}
