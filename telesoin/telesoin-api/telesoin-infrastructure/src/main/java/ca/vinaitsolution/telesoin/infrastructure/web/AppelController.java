package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.communication.ConsulterLesCorrespondants;
import ca.vinaitsolution.telesoin.application.communication.PasserUnAppel;
import ca.vinaitsolution.telesoin.domain.communication.DepotAppels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import ca.vinaitsolution.telesoin.infrastructure.sonnerie.SonnerieDesAppareils;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.SignauxPersonnels;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.DiffuseurTempsReel;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Appels audio et vidéo (section 10.6 de l'avis).
 *
 * <p>Le jeton d'accès au serveur média est rendu <strong>à chaque entrée</strong>, jamais mis en
 * cache : sa durée de vie est de cinq minutes, et un jeton conservé serait un droit d'entrée dans
 * une salle dont on est sorti.
 *
 * <p>Chaque ouverture et chaque entrée sont annoncées sur le fil temps réel de l'usager : c'est ce
 * qui fait sonner l'appareil du correspondant, plutôt que de l'obliger à rafraîchir son écran.
 */
@RestController
@RequestMapping("/api/appels")
public class AppelController {

    private final PasserUnAppel passerUnAppel;
    private final ConsulterLesCorrespondants consulterLesCorrespondants;
    private final DiffuseurTempsReel diffuseur;
    private final FournisseurContexte fournisseurContexte;
    private final SignauxPersonnels signaux;
    private final SonnerieDesAppareils sonnerie;

    /** Les annonces d'un geste sur un appel : fil du dossier, signal individuel, sonnerie des téléphones (US-634). */
    public record Annonces(DiffuseurTempsReel diffuseur, SignauxPersonnels signaux, SonnerieDesAppareils sonnerie) {
    }

    public AppelController(PasserUnAppel passerUnAppel,
                           ConsulterLesCorrespondants consulterLesCorrespondants,
                           FournisseurContexte fournisseurContexte, Annonces annonces) {
        this.passerUnAppel = passerUnAppel;
        this.consulterLesCorrespondants = consulterLesCorrespondants;
        this.diffuseur = annonces.diffuseur();
        this.fournisseurContexte = fournisseurContexte;
        this.signaux = annonces.signaux();
        this.sonnerie = annonces.sonnerie();
    }

    /** {@code nature} : identifiant d'une valeur active du référentiel « nature-d-appel ». */
    public record DemandeAppel(@NotNull UUID usager, @NotNull UUID nature,
                               boolean avecVideo, UUID alerteLiee) {
    }

    /**
     * Ce que le client reçoit pour rejoindre : l'appel, et de quoi entrer dans la salle.
     *
     * <p>{@code relais} porte les identifiants éphémères du relais TURN sur 443/TLS (ADR-0048) :
     * cette réponse est la seule qui les contienne, et elle ne part qu'au participant dont le droit
     * d'entrer vient d'être vérifié. La diffusion temps réel de l'appel n'en porte jamais.
     */
    public record VueAcces(PasserUnAppel.VueAppel appel, String jeton, String nomDeSalle,
                           String adresseServeur, Instant expireA, boolean peutPublier,
                           List<VueRelais> relais) {
    }

    /** Un relais média, aux noms des champs du client. */
    public record VueRelais(List<String> adresses, String utilisateur, String motDePasse,
                            Instant expireA) {
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueAcces ouvrir(HttpServletRequest requete, @Valid @RequestBody DemandeAppel demande) {
        ContexteAutorisation contexte = contexte(requete);

        PasserUnAppel.AccesAUnAppel acces = passerUnAppel.ouvrir(contexte,
                new IdentifiantUsager(demande.usager()), demande.nature(), demande.avecVideo(),
                demande.alerteLiee());

        // C'est cette annonce qui fait sonner l'appareil du correspondant — sur son écran du dossier, et, par son
        // signal individuel, où qu'il soit dans l'application (US-633).
        annoncer(contexte, acces.appel());
        return versVue(acces);
    }

    @PostMapping("/{identifiant}/entree")
    public VueAcces rejoindre(HttpServletRequest requete, @PathVariable String identifiant) {
        ContexteAutorisation contexte = contexte(requete);
        PasserUnAppel.AccesAUnAppel acces = passerUnAppel.rejoindre(contexte, identifiant);
        annoncer(contexte, acces.appel());
        return versVue(acces);
    }

    /*
     * Les clôtures sont annoncées comme l'ouverture (US-633) : sans elles, le téléphone de l'usager sonnait encore
     * après que l'infirmière eut annulé, et l'infirmière restait seule dans la salle d'un appel refusé.
     */

    @PostMapping("/{identifiant}/sortie")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void quitter(HttpServletRequest requete, @PathVariable String identifiant) {
        ContexteAutorisation contexte = contexte(requete);
        annoncer(contexte, passerUnAppel.quitter(contexte, identifiant));
    }

    @PostMapping("/{identifiant}/fin")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void terminer(HttpServletRequest requete, @PathVariable String identifiant) {
        ContexteAutorisation contexte = contexte(requete);
        annoncer(contexte, passerUnAppel.terminer(contexte, identifiant));
    }

    @PostMapping("/{identifiant}/annulation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void annuler(HttpServletRequest requete, @PathVariable String identifiant) {
        ContexteAutorisation contexte = contexte(requete);
        annoncer(contexte, passerUnAppel.annuler(contexte, identifiant));
    }

    /** Le correspondant décline l'appel qui sonne (US-633) : « Refusé », annoncé à l'appelant. */
    @PostMapping("/{identifiant}/refus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refuser(HttpServletRequest requete, @PathVariable String identifiant) {
        ContexteAutorisation contexte = contexte(requete);
        annoncer(contexte, passerUnAppel.refuser(contexte, identifiant));
    }

    /*
     * La sonnerie des téléphones (US-634) suit le même geste : un appel ouvert fait sonner le téléphone de l'usager même
     * application fermée; répondu, refusé ou clos, il le fait taire — ici comme chez le proche.
     */
    private void annoncer(ContexteAutorisation contexte, PasserUnAppel.VueAppel appel) {
        diffuseur.diffuserUnAppel(appel.usager(), appel);
        signaux.appel(IdentifiantUsager.de(appel.usager()), appel);
        sonnerie.annoncer(contexte.etablissement(), appel);
    }

    /**
     * Qui l'on peut appeler, et qui est joignable maintenant.
     *
     * <p>Appeler « vers le dossier » sans savoir si quelqu'un est là pour décrocher décourage
     * d'essayer une seconde fois — et le télésuivi perd le canal par lequel l'usager aurait signalé
     * qu'il ne va pas bien.
     */
    @GetMapping("/usagers/{identifiantUsager}/correspondants")
    public java.util.List<ConsulterLesCorrespondants.Correspondant> correspondants(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        return consulterLesCorrespondants.executer(contexte(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    @GetMapping("/usagers/{identifiantUsager}/ouverts")
    public java.util.List<PasserUnAppel.VueAppel> ouverts(HttpServletRequest requete,
                                                          @PathVariable UUID identifiantUsager) {
        return passerUnAppel.appelsOuvertsDe(contexte(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    @GetMapping("/usagers/{identifiantUsager}")
    public Page<PasserUnAppel.VueAppel> historique(HttpServletRequest requete,
                                                   @PathVariable UUID identifiantUsager,
                                                   @RequestParam(required = false) Integer page,
                                                   @RequestParam(required = false) Integer taille) {
        return passerUnAppel.historique(contexte(requete),
                new IdentifiantUsager(identifiantUsager), Pagination.de(page, taille));
    }

    @GetMapping("/compteurs")
    public VueCompteurs compteurs(HttpServletRequest requete,
                                  @RequestParam(required = false) Integer jours) {
        DepotAppels.CompteursAppels compteurs =
                passerUnAppel.compteurs(contexte(requete), jours == null ? 30 : jours);
        return new VueCompteurs(compteurs.ouverts(), compteurs.aboutis(), compteurs.manques(),
                compteurs.dureeTotale().toMinutes());
    }

    public record VueCompteurs(long ouverts, long aboutis, long manques, long dureeTotaleMinutes) {
    }

    private static VueAcces versVue(PasserUnAppel.AccesAUnAppel acces) {
        return new VueAcces(acces.appel(), acces.jeton().jeton(), acces.jeton().nomDeSalle(),
                acces.jeton().adresseServeur(), acces.jeton().expireA(),
                acces.jeton().peutPublier(), acces.jeton().relais().stream()
                        .map(r -> new VueRelais(r.adresses(), r.utilisateur(), r.motDePasse(),
                                r.expireA()))
                        .toList());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
