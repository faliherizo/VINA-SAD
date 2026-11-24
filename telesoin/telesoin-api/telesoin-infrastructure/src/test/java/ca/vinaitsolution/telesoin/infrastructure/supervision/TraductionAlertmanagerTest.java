package ca.vinaitsolution.telesoin.infrastructure.supervision;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.incident.AlerteRecue;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Traduction d'une notification d'Alertmanager (ADR-0100)")
class TraductionAlertmanagerTest {

    private static final Instant DEBUT = Instant.parse("2026-11-24T14:00:00Z");
    private static final Instant FIN = Instant.parse("2026-11-24T15:30:00Z");

    private static NotificationAlertmanager.Alerte alerte(String statut, Map<String, String> annotations) {
        return new NotificationAlertmanager.Alerte(statut, Map.of("alertname", "TelesoinSondeSynthetiqueEnEchec",
                "gravite", "P1", "instance", "api-1:8080"), annotations, DEBUT, FIN, "a1b2c3d4e5f60718");
    }

    @Test
    @DisplayName("le corps réel d'Alertmanager (version 4) se lit, champs inconnus ignorés")
    void corpsReel() throws Exception {
        String corps = """
                {"receiver": "telesoin", "status": "resolved", "version": "4", "groupKey": "{}:{}",
                 "truncatedAlerts": 0, "externalURL": "http://alertmanager:9093",
                 "alerts": [{"status": "resolved", "labels": {"alertname": "TelesoinInterfacePanne", "gravite": "P2",
                   "flux": "ADT"}, "annotations": {"resume": "Flux ADT en panne."},
                   "startsAt": "2026-11-24T14:00:00.123Z", "endsAt": "2026-11-24T15:00:00Z",
                   "generatorURL": "http://prometheus/graph", "fingerprint": "0f0f0f0f0f0f0f0f"}]}""";
        NotificationAlertmanager notification = new ObjectMapper().registerModule(new JavaTimeModule())
                .configure(com.fasterxml.jackson.databind.DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
                .readValue(corps, NotificationAlertmanager.class);

        assertThat(TraductionAlertmanager.traduire(notification)).singleElement().isEqualTo(new AlerteRecue(
                "0f0f0f0f0f0f0f0f", "TelesoinInterfacePanne", GraviteDIncident.P2, EtatDuSignal.RESOLU,
                "Flux ADT en panne.", Instant.parse("2026-11-24T14:00:00.123Z"),
                java.util.Optional.of(Instant.parse("2026-11-24T15:00:00Z"))));
    }

    @Test
    @DisplayName("firing : déclenchement, la fin annoncée ignorée; resolved : résolution à endsAt")
    void etats() {
        List<AlerteRecue> alertes = TraductionAlertmanager.traduire(new NotificationAlertmanager("4", List.of(
                alerte("firing", Map.of("resume", "Échec")), alerte("resolved", Map.of("resume", "Échec")))));

        assertThat(alertes.get(0).etat()).isEqualTo(EtatDuSignal.DECLENCHE);
        assertThat(alertes.get(0).retabliA()).isEmpty();
        assertThat(alertes.get(1).etat()).isEqualTo(EtatDuSignal.RESOLU);
        assertThat(alertes.get(1).retabliA()).contains(FIN);
        assertThat(alertes.get(0).empreinte()).isEqualTo("a1b2c3d4e5f60718");
        assertThat(alertes.get(0).gravite()).isEqualTo(GraviteDIncident.P1);
    }

    @Test
    @DisplayName("un état inconnu reste inconnu (la réception l'écartera); résumé repris de summary à défaut")
    void inconnusEtDefauts() {
        List<AlerteRecue> alertes = TraductionAlertmanager.traduire(new NotificationAlertmanager("4", List.of(
                alerte("silenced", Map.of("summary", "En anglais")),
                new NotificationAlertmanager.Alerte(null, null, null, DEBUT, null, "abc"))));

        assertThat(alertes.get(0).etat()).isNull();
        assertThat(alertes.get(0).resume()).isEqualTo("En anglais");
        assertThat(alertes.get(1).etat()).isNull();
        assertThat(alertes.get(1).alerte()).isNull();
        assertThat(alertes.get(1).gravite()).isEqualTo(GraviteDIncident.NON_QUALIFIEE);
        assertThat(alertes.get(1).resume()).isNull();
    }

    @Test
    @DisplayName("une notification sans alerte n'en donne aucune; un autre format est refusé entier")
    void formats() {
        assertThat(TraductionAlertmanager.traduire(new NotificationAlertmanager("4", null))).isEmpty();
        assertThatThrownBy(() -> TraductionAlertmanager.traduire(new NotificationAlertmanager("3", List.of())))
                .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("version 4");
        assertThatThrownBy(() -> TraductionAlertmanager.traduire(null)).isInstanceOf(RegleMetierViolee.class);
    }
}
