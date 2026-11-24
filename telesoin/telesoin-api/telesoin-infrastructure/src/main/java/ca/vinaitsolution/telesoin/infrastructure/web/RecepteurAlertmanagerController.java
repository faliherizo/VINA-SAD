package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.incident.RecevoirLesAlertes;
import ca.vinaitsolution.telesoin.infrastructure.supervision.NotificationAlertmanager;
import ca.vinaitsolution.telesoin.infrastructure.supervision.TraductionAlertmanager;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * Récepteur webhook d'Alertmanager (Devis 13.8, 14.4; ADR-0100) : point d'entrée de système, appelé par la
 * supervision et par aucun écran. Il a sa propre chaîne de sécurité ({@code ConfigurationRecepteurDAlertes}) : le
 * seul porteur du jeton d'Alertmanager y entre, sans session ni jeton anti-rejeu.
 *
 * <p>Réponse 200 avec ce que la réception a fait des alertes, y compris celles écartées : Alertmanager ne relit pas
 * le corps, mais l'exploitation le lit dans ses journaux en cas de doute.
 */
@RestController
public class RecepteurAlertmanagerController {

    private final RecevoirLesAlertes recevoir;

    public RecepteurAlertmanagerController(RecevoirLesAlertes recevoir) {
        this.recevoir = recevoir;
    }

    /* Adresse écrite en littéral : la vérification des adresses orphelines lit les annotations, non les constantes. */
    @PostMapping("/api/supervision/alertmanager")
    @Operation(summary = "Recevoir une notification d'Alertmanager (webhook, format version 4)",
            description = "Consigne chaque alerte au registre des incidents d'exploitation, en ajout seul : "
                    + "« firing » déclenche, « resolved » rétablit; la gravité vient de l'étiquette « gravite ». "
                    + "Rend le nombre d'alertes consignées, déjà connues (notifications répétées) et écartées "
                    + "(malformées). 422 si la notification n'est pas au format version 4.",
            security = @SecurityRequirement(name = ConfigurationOpenApi.JETON_D_ALERTMANAGER))
    public RecevoirLesAlertes.Reception recevoir(@RequestBody NotificationAlertmanager notification) {
        return recevoir.recevoir(TraductionAlertmanager.traduire(notification));
    }
}
