package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.communication.echanges.AppelerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.ConsulterLesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.EchangerDansUnFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange.Invitation;
import ca.vinaitsolution.telesoin.application.communication.echanges.GererLesGroupesDEchange.NouveauGroupe;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.ContenuDePiece;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.Envoi;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.FichierRecu;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAccesAppel;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAnnuaireDesEchanges;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueAppelDeFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDesDiscussions;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueDuFil;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueFilOuvert;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueMessageDEchange;
import ca.vinaitsolution.telesoin.application.communication.echanges.VuesDesEchanges.VueTrouvaille;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/**
 * Les échanges sécurisés entre intervenants, et avec les partenaires admis (addenda 1, Q35; ADR-0182) : discussions,
 * fils, messages, pièces, groupes, fils à deux, appels. Refus par défaut, fil hors de portée introuvable, journal sans
 * le texte : tout se décide dans les cas d'utilisation; cette classe ne fait que traduire HTTP.
 */
@RestController
@RequestMapping("/api/echanges")
public class EchangesController {

    private static final String FIL = "/fils/{fil}";
    private static final String MESSAGE = FIL + "/messages/{message}";
    private static final String APPEL = FIL + "/appels/{appel}";

    private final ConsulterLesEchanges consulter;
    private final EchangerDansUnFil echanger;
    private final GererLesGroupesDEchange gerer;
    private final AppelerDansUnFil appeler;
    private final FournisseurContexte fournisseurContexte;

    /** Les cas d'utilisation des échanges, regroupés : quatre dépendances se permuteraient. */
    public record CasDesEchanges(ConsulterLesEchanges consulter, EchangerDansUnFil echanger,
                                 GererLesGroupesDEchange gerer, AppelerDansUnFil appeler) {
    }

    public EchangesController(CasDesEchanges cas, FournisseurContexte fournisseurContexte) {
        this.consulter = cas.consulter();
        this.echanger = cas.echanger();
        this.gerer = cas.gerer();
        this.appeler = cas.appeler();
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Le nom d'un groupe à créer, et les collègues à y faire entrer. */
    public record DemandeGroupe(@NotBlank @Size(max = 80) String nom, @Size(max = 200) List<String> membres) {
    }

    /** Le collègue avec qui ouvrir le fil à deux. */
    public record DemandeADeux(@NotBlank @Size(max = 128) String compte) {
    }

    /** Un message : le texte, et au besoin la réponse privée et le message auquel il répond. */
    public record DemandeMessageDEchange(@Size(max = 4000) String texte, @Size(max = 128) String priveA, String repondA) {
    }

    /** Le nouveau texte d'un message. */
    public record DemandeModificationDEchange(@Size(max = 4000) String texte) {
    }

    /** Une réaction de l'ensemble fermé : pouce, fait, merci, regarde. */
    public record DemandeReaction(@NotBlank @Size(max = 16) String reaction) {
    }

    /** Une personne à faire entrer dans un groupe, et son rôle. */
    public record DemandeParticipant(@NotBlank @Size(max = 128) String compte, @Size(max = 16) String role) {
    }

    /** Le nouveau rôle d'une personne du groupe. */
    public record DemandeRole(@NotBlank @Size(max = 16) String role) {
    }

    /** Avec ou sans l'image. */
    public record DemandeAppelDeFil(boolean avecVideo) {
    }

    @GetMapping
    public VueDesDiscussions discussionsDesEchanges(HttpServletRequest requete) {
        return consulter.discussions(contexte(requete));
    }

    @GetMapping("/annuaire")
    public VueAnnuaireDesEchanges annuaireDesEchanges(HttpServletRequest requete) {
        return consulter.annuaire(contexte(requete));
    }

    @GetMapping("/recherche")
    public List<VueTrouvaille> rechercherDansLesEchanges(HttpServletRequest requete, @RequestParam("q") String terme) {
        return consulter.rechercher(contexte(requete), terme);
    }

    @GetMapping("/appels/entrants")
    public List<VueAppelDeFil> appelsEntrantsDesEchanges(HttpServletRequest requete) {
        return appeler.entrants(contexte(requete));
    }

    @PostMapping("/groupes")
    @ResponseStatus(HttpStatus.CREATED)
    public VueFilOuvert creerUnGroupeDEchange(HttpServletRequest requete, @Valid @RequestBody DemandeGroupe demande) {
        return gerer.creer(contexte(requete), new NouveauGroupe(demande.nom(), demande.membres()));
    }

    /** Le fil à deux : 201 s'il vient de naître, 200 s'il existait. */
    @PostMapping("/a-deux")
    public ResponseEntity<VueFilOuvert> ouvrirUnFilADeux(HttpServletRequest requete,
                                                    @Valid @RequestBody DemandeADeux demande) {
        VueFilOuvert ouvert = gerer.ouvrirADeux(contexte(requete), demande.compte());
        return ResponseEntity.status(ouvert.cree() ? HttpStatus.CREATED : HttpStatus.OK).body(ouvert);
    }

    @GetMapping(FIL)
    public VueDuFil lireUnFilDEchange(HttpServletRequest requete, @PathVariable String fil) {
        return consulter.fil(contexte(requete), fil);
    }

    @PostMapping(FIL + "/lecture")
    public VueFilOuvert marquerUnFilLu(HttpServletRequest requete, @PathVariable String fil) {
        return echanger.marquerLu(contexte(requete), fil);
    }

    @PostMapping(value = FIL + "/messages", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueMessageDEchange envoyerUnEchange(HttpServletRequest requete, @PathVariable String fil,
                              @Valid @RequestBody DemandeMessageDEchange demande) {
        return echanger.envoyer(contexte(requete), fil, new Envoi(demande.texte(), demande.priveA(),
                demande.repondA(), List.of()));
    }

    @PostMapping(value = FIL + "/messages/avec-pieces", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public VueMessageDEchange envoyerUnEchangeAvecPieces(HttpServletRequest requete, @PathVariable String fil,
                                        @RequestParam(value = "texte", required = false) String texte,
                                        @RequestParam(value = "priveA", required = false) String priveA,
                                        @RequestParam(value = "repondA", required = false) String repondA,
                                        @RequestParam(value = "fichiers", required = false) List<MultipartFile> fichiers) {
        return echanger.envoyer(contexte(requete), fil, new Envoi(texte, priveA, repondA, lire(fichiers)));
    }

    @PutMapping(MESSAGE)
    public VueMessageDEchange modifierUnEchange(HttpServletRequest requete, @PathVariable String fil, @PathVariable String message,
                               @Valid @RequestBody DemandeModificationDEchange demande) {
        return echanger.modifier(contexte(requete), fil, message, demande.texte());
    }

    @PostMapping(MESSAGE + "/suppression")
    public VueMessageDEchange supprimerUnEchange(HttpServletRequest requete, @PathVariable String fil, @PathVariable String message) {
        return echanger.supprimer(contexte(requete), fil, message);
    }

    @PostMapping(MESSAGE + "/reactions")
    public VueMessageDEchange reagirAUnEchange(HttpServletRequest requete, @PathVariable String fil, @PathVariable String message,
                             @Valid @RequestBody DemandeReaction demande) {
        return echanger.reagir(contexte(requete), fil, message, demande.reaction());
    }

    @GetMapping(FIL + "/pieces/{piece}/contenu")
    public ResponseEntity<byte[]> telechargerUnePieceDEchange(HttpServletRequest requete, @PathVariable String fil,
                                        @PathVariable String piece) {
        ContenuDePiece contenu = consulter.piece(contexte(requete), fil, piece);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(contenu.typeDuContenu()))
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(contenu.nomDuFichier(), StandardCharsets.UTF_8).build().toString())
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .header("X-Content-Type-Options", "nosniff")
                .body(contenu.octets());
    }

    @PostMapping(FIL + "/participants")
    @ResponseStatus(HttpStatus.CREATED)
    public VueFilOuvert inviterDansUnFil(HttpServletRequest requete, @PathVariable String fil,
                                @Valid @RequestBody DemandeParticipant demande) {
        return gerer.inviter(contexte(requete), fil, new Invitation(demande.compte(), demande.role()));
    }

    @PutMapping(FIL + "/participants/{compte}/role")
    public VueFilOuvert changerUnRoleDansUnFil(HttpServletRequest requete, @PathVariable String fil,
                                      @PathVariable String compte, @Valid @RequestBody DemandeRole demande) {
        return gerer.changerLeRole(contexte(requete), fil, new Invitation(compte, demande.role()));
    }

    @PostMapping(FIL + "/participants/{compte}/retrait")
    public VueFilOuvert retirerDUnFil(HttpServletRequest requete, @PathVariable String fil, @PathVariable String compte) {
        return gerer.retirer(contexte(requete), fil, compte);
    }

    @PostMapping(FIL + "/archivage")
    public VueFilOuvert archiverUnFil(HttpServletRequest requete, @PathVariable String fil) {
        return gerer.archiver(contexte(requete), fil);
    }

    @PostMapping(FIL + "/appels")
    @ResponseStatus(HttpStatus.CREATED)
    public VueAccesAppel lancerUnAppelDeFil(HttpServletRequest requete, @PathVariable String fil,
                                @RequestBody DemandeAppelDeFil demande) {
        return appeler.lancer(contexte(requete), fil, demande.avecVideo());
    }

    @PostMapping(APPEL + "/entree")
    public VueAccesAppel rejoindreUnAppelDeFil(HttpServletRequest requete, @PathVariable String fil, @PathVariable String appel) {
        return appeler.rejoindre(contexte(requete), fil, appel);
    }

    @PostMapping(APPEL + "/sortie")
    public VueAppelDeFil quitterUnAppelDeFil(HttpServletRequest requete, @PathVariable String fil, @PathVariable String appel) {
        return appeler.quitter(contexte(requete), fil, appel);
    }

    @PostMapping(APPEL + "/refus")
    public VueAppelDeFil ignorerUnAppelDeFil(HttpServletRequest requete, @PathVariable String fil, @PathVariable String appel) {
        return appeler.ignorer(contexte(requete), fil, appel);
    }

    private static List<FichierRecu> lire(List<MultipartFile> fichiers) {
        List<FichierRecu> recus = new ArrayList<>();
        for (MultipartFile fichier : fichiers == null ? List.<MultipartFile>of() : fichiers) {
            try {
                recus.add(new FichierRecu(fichier.getOriginalFilename(), fichier.getBytes()));
            } catch (IOException illisible) {
                throw new RegleMetierViolee("refus.infrastructure.web.echanges.fichier-illisible",
                        "Le fichier n'a pas pu être lu. Réessayez.");
            }
        }
        return recus;
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
