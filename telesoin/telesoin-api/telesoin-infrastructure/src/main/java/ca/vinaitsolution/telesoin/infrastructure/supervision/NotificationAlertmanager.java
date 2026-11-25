package ca.vinaitsolution.telesoin.infrastructure.supervision;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Le corps qu'Alertmanager envoie à un récepteur {@code webhook_configs}, format version 4 (ADR-0100). Seuls les
 * champs lus sont déclarés; les autres (groupKey, receiver, externalURL…) sont ignorés.
 */
public record NotificationAlertmanager(String version, List<Alerte> alerts) {

    /**
     * Une alerte du groupe notifié.
     *
     * @param status      {@code firing} ou {@code resolved}
     * @param fingerprint l'empreinte qu'Alertmanager calcule sur les étiquettes
     */
    public record Alerte(String status, Map<String, String> labels, Map<String, String> annotations,
                         Instant startsAt, Instant endsAt, String fingerprint) {
    }
}
