package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.rappel.ConsulterMesRappels;
import ca.vinaitsolution.telesoin.application.communication.ConsulterMaMessagerie;
import ca.vinaitsolution.telesoin.application.communication.EchangerDesMessages;
import ca.vinaitsolution.telesoin.application.rappel.ReglerLesRappels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.AnnoncesDeLaMessagerie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rappels et messagerie (sections 10.3, 10.4 et 10.6 de l'avis).
 *
 * <p>Les rappels sont calculés à la demande depuis les occurrences attendues : aucun calendrier
 * parallèle ne peut diverger du protocole. La messagerie reste interne — les messages ne quittent
 * jamais la plateforme.
 */
@RestController
@RequestMapping("/api/communication")
public class CommunicationController {

    private final ConsulterMesRappels consulterMesRappels;
    private final EchangerDesMessages echangerDesMessages;
    private final ConsulterMaMessagerie consulterMaMessagerie;
    private final ReglerLesRappels reglerLesRappels;
    private final FournisseurContexte fournisseurContexte;
    private final AnnoncesDeLaMessagerie annonces;

    public CommunicationController(ConsulterMesRappels consulterMesRappels,
                                   EchangerDesMessages echangerDesMessages,
                                   FournisseurContexte fournisseurContexte,
                                   ConsulterMaMessagerie consulterMaMessagerie,
                                   ReglerLesRappels reglerLesRappels, AnnoncesDeLaMessagerie annonces) {
        this.annonces = annonces;
        this.consulterMaMessagerie = consulterMaMessagerie;
        this.consulterMesRappels = consulterMesRappels;
        this.echangerDesMessages = echangerDesMessages;
        this.reglerLesRappels = reglerLesRappels;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeMessage(@NotBlank String contenu) {
    }

    /**
     * Ma messagerie : ce qui m'attend, tous fils confondus.
     *
     * <p>Sans elle, un fil ne se découvrait qu'en ouvrant le dossier de la personne concernée. Une
     * intervenante qui n'ouvrait pas ce dossier ce jour-là ne voyait rien, et l'usager concluait
     * qu'on ne lui répondait pas.
     */
    @GetMapping("/mes-conversations")
    public ConsulterMaMessagerie.Resume mesConversations(HttpServletRequest requete) {
        return consulterMaMessagerie.executer(fournisseurContexte.depuis(requete));
    }

    /**
     * Horaire des rappels de l'établissement.
     *
     * <p>Lisible plus largement qu'il n'est modifiable : une intervenante qui constate qu'un usager
     * ne reçoit rien doit pouvoir vérifier l'horaire avant de conclure à une panne.
     */
    @GetMapping("/reglage-des-rappels")
    public ReglerLesRappels.VueReglage reglageDesRappels(HttpServletRequest requete) {
        return reglerLesRappels.consulter(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/reglage-des-rappels")
    public ReglerLesRappels.VueReglage reglerLesRappels(@Valid @RequestBody CommandeReglage corps,
                                                        HttpServletRequest requete) {
        return reglerLesRappels.enregistrer(fournisseurContexte.depuis(requete),
                new ReglerLesRappels.Commande(corps.debutDeLaJournee(), corps.finDeLaJournee(),
                        corps.avanceEnMinutes(), corps.graceEnMinutes(), corps.fuseau()));
    }

    /**
     * Bornes reprises du domaine, et non inventées ici.
     *
     * <p>Elles ne remplacent pas les invariantes de {@code ReglageDesRappels} : elles refusent la
     * saisie absurde au plus tôt, avec un message que le formulaire sait placer sur le bon champ.
     */
    public record CommandeReglage(
            @NotBlank String debutDeLaJournee,
            @NotBlank String finDeLaJournee,
            @Min(1) @Max(1440) int avanceEnMinutes,
            @Min(1) @Max(1440) int graceEnMinutes,
            // Facultatif : vide, les rappels suivent le fuseau de l'établissement (DYN-05).
            String fuseau) {
    }

    @GetMapping("/usagers/{identifiantUsager}/rappels")
    public List<ConsulterMesRappels.VueRappel> rappels(HttpServletRequest requete,
                                                        @PathVariable UUID identifiantUsager) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulterMesRappels.executer(contexte, new IdentifiantUsager(identifiantUsager));
    }

    @GetMapping("/usagers/{identifiantUsager}/messages")
    public Page<EchangerDesMessages.VueMessage> fil(HttpServletRequest requete,
                                                     @PathVariable UUID identifiantUsager,
                                                     @RequestParam(required = false) Integer page,
                                                     @RequestParam(required = false) Integer taille) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return echangerDesMessages.fil(contexte, new IdentifiantUsager(identifiantUsager),
                Pagination.de(page, taille));
    }

    @PostMapping("/usagers/{identifiantUsager}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse envoyer(HttpServletRequest requete,
                                                 @PathVariable UUID identifiantUsager,
                                                 @Valid @RequestBody DemandeMessage demande) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        IdentifiantUsager usager = new IdentifiantUsager(identifiantUsager);
        UUID identifiant = echangerDesMessages.envoyer(contexte, usager, demande.contenu());
        // Par HTTP comme par STOMP : le fil ouvert et les personnes concernées l'apprennent aussitôt (US-633).
        annonces.messageEnregistre(contexte, usager, identifiant);
        return new EspaceUsagerController.Accuse(identifiant.toString(), "Message envoyé.");
    }

    @PostMapping("/messages/{identifiantMessage}/lecture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void marquerLu(HttpServletRequest requete, @PathVariable UUID identifiantMessage) {
        echangerDesMessages.marquerLu(fournisseurContexte.depuis(requete), identifiantMessage)
                .ifPresent(annonces::lectureConsignee);
    }
}
