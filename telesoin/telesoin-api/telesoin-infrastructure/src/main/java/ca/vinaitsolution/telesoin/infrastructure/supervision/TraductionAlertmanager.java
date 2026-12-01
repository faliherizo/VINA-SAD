package ca.vinaitsolution.telesoin.infrastructure.supervision;

import ca.vinaitsolution.telesoin.application.incident.AlerteRecue;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Traduit une notification d'Alertmanager dans le vocabulaire du registre des incidents (ADR-0100).
 *
 * <p>{@code firing} est un déclenchement, {@code resolved} une résolution; tout autre état reste inconnu
 * ({@code null}) et l'alerte sera écartée par la réception. Une alerte résolue porte sa fin ({@code endsAt}); une
 * alerte déclenchée n'en a pas encore — le {@code endsAt} qu'Alertmanager y met n'est qu'une échéance de résolution
 * automatique, ignorée. La gravité vient de l'étiquette {@code gravite} des règles Télésoin, le résumé de
 * l'annotation {@code resume}, à défaut {@code summary}.
 */
public final class TraductionAlertmanager {

    static final String VERSION = "4";

    private TraductionAlertmanager() {
    }

    /** Les alertes de la notification; une notification d'un autre format est refusée entière. */
    public static List<AlerteRecue> traduire(NotificationAlertmanager notification) {
        if (notification == null || !VERSION.equals(notification.version())) {
            throw new RegleMetierViolee("refus.infrastructure.supervision.notification-alertmanager-attendue-format-version",
                    "Notification d'Alertmanager attendue au format version {{version}}.",
                    ParametreDeRefus.texte("version", String.valueOf(VERSION)));
        }
        return Optional.ofNullable(notification.alerts()).orElse(List.of()).stream()
                .map(TraductionAlertmanager::alerte).toList();
    }

    private static AlerteRecue alerte(NotificationAlertmanager.Alerte alerte) {
        Map<String, String> etiquettes = Optional.ofNullable(alerte.labels()).orElse(Map.of());
        Map<String, String> annotations = Optional.ofNullable(alerte.annotations()).orElse(Map.of());
        EtatDuSignal etat = etat(alerte.status());
        return new AlerteRecue(alerte.fingerprint(), etiquettes.get("alertname"),
                GraviteDIncident.deLEtiquette(etiquettes.get("gravite")), etat,
                annotations.getOrDefault("resume", annotations.get("summary")), alerte.startsAt(),
                etat == EtatDuSignal.RESOLU ? Optional.ofNullable(alerte.endsAt()) : Optional.empty());
    }

    private static EtatDuSignal etat(String statut) {
        if ("firing".equals(statut)) {
            return EtatDuSignal.DECLENCHE;
        }
        return "resolved".equals(statut) ? EtatDuSignal.RESOLU : null;
    }
}
