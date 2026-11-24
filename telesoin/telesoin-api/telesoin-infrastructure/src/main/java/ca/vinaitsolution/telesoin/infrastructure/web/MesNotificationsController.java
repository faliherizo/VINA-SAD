package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.notification.ConsulterMesNotifications;
import ca.vinaitsolution.telesoin.application.notification.EnregistrerMonAppareil;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les notifications de la personne connectée (critères 6.5 et 6.7, ADR-0095) : celles livrées dans l'application
 * depuis sept jours — les suivantes arrivent sur la voie temps réel, file {@code /user/queue/notifications} —, et
 * l'enregistrement de son appareil mobile pour les notifications poussées.
 */
@RestController
@RequestMapping("/api/notifications")
public class MesNotificationsController {

    private final ConsulterMesNotifications consulter;
    private final EnregistrerMonAppareil appareil;
    private final FournisseurContexte fournisseurContexte;

    public MesNotificationsController(ConsulterMesNotifications consulter, EnregistrerMonAppareil appareil,
                                      FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.appareil = appareil;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le jeton de la passerelle (format Expo) et la plateforme de l'appareil, IOS ou ANDROID. */
    public record DemandeAppareil(String jeton, String plateforme) {
    }

    @GetMapping
    public List<ConsulterMesNotifications.VueNotification> mesNotifications(HttpServletRequest requete) {
        return consulter.mesNotifications(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/appareils")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void enregistrerMonAppareil(HttpServletRequest requete, @RequestBody DemandeAppareil demande) {
        appareil.enregistrer(fournisseurContexte.depuis(requete), demande.jeton(), demande.plateforme());
    }
}
