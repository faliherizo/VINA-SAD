package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.communication.EnregistrerUnAppareilDeSonnerie;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Inscription du téléphone de l'usager, ou de son proche, à la sonnerie des appels de son dossier (US-634, ADR-0251).
 * Appelée par l'application mobile à l'ouverture de la session, et au retrait à la déconnexion : un téléphone prêté
 * ou revendu ne sonne plus pour l'ancien titulaire.
 */
@RestController
@RequestMapping("/api/appels/appareils-de-sonnerie")
public class AppareilsDeSonnerieController {

    private final EnregistrerUnAppareilDeSonnerie inscription;
    private final FournisseurContexte fournisseurContexte;

    public AppareilsDeSonnerieController(EnregistrerUnAppareilDeSonnerie inscription,
                                         FournisseurContexte fournisseurContexte) {
        this.inscription = inscription;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** {@code voie} : APNS_VOIP (iOS, PushKit) ou FCM (Android). */
    public record DemandeInscription(@NotNull UUID usager, @NotBlank @Size(max = 4096) String jeton,
                                     @NotBlank String voie) {
    }

    public record DemandeRetrait(@NotBlank @Size(max = 4096) String jeton) {
    }

    @PutMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void inscrire(HttpServletRequest requete, @Valid @RequestBody DemandeInscription demande) {
        inscription.enregistrer(fournisseurContexte.depuis(requete), new IdentifiantUsager(demande.usager()),
                demande.jeton(), demande.voie());
    }

    @PostMapping("/retrait")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete, @Valid @RequestBody DemandeRetrait demande) {
        inscription.retirer(fournisseurContexte.depuis(requete), demande.jeton());
    }
}
