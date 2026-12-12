package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.AfficherLeNam;
import ca.vinaitsolution.telesoin.application.usager.GererLaFicheUsager;
import ca.vinaitsolution.telesoin.application.usager.ProchesConnus;
import ca.vinaitsolution.telesoin.application.usager.GererLesConsignesDeSecurite;
import ca.vinaitsolution.telesoin.application.usager.RechercherDesUsagers;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Fiche usager SAD (critères 3.2 à 3.5 du Devis, ADR-0026) : recherche multicritère, fiche synthèse,
 * historique de la fiche et consignes de sécurité. Les droits se décident par permission dans les cas
 * d'utilisation; les saisies se valident dans le domaine, qui dit quel champ corriger. Le NAM entier se demande par
 * un geste consigné au journal (maquette E05, Q-E05-2; ADR-0181, note 3).
 */
@RestController
@RequestMapping("/api/registre-usagers")
public class FicheUsagerController {

    private final GererLaFicheUsager fiche;
    private final GererLesConsignesDeSecurite consignes;
    private final RechercherDesUsagers recherche;
    private final AfficherLeNam affichageDuNam;
    private final ProchesConnus prochesConnus;
    private final FournisseurContexte fournisseurContexte;

    public FicheUsagerController(GererLaFicheUsager fiche, GererLesConsignesDeSecurite consignes,
                                 RechercherDesUsagers recherche, AfficherLeNam affichageDuNam,
                                 ProchesConnus prochesConnus, FournisseurContexte fournisseurContexte) {
        this.fiche = fiche;
        this.consignes = consignes;
        this.recherche = recherche;
        this.affichageDuNam = affichageDuNam;
        this.prochesConnus = prochesConnus;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Les proches déjà connus, proposés dès trois lettres à l'inscription d'une personne-ressource (US-603). */
    @GetMapping("/proches-connus")
    public List<ProchesConnus.ProchePropose> prochesConnus(HttpServletRequest requete,
                                                           @RequestParam(required = false) String saisie) {
        return prochesConnus.chercher(contexte(requete), saisie);
    }

    /** Le motif d'un retrait, obligatoire. */
    public record DemandeRetrait(String motif) {
    }

    /** Suggestions d'un sélecteur d'usager : dès trois caractères du nom, dix au plus (US-635, ADR-0239). */
    @GetMapping("/recherche/suggestions")
    public List<RechercherDesUsagers.VueResultat> suggestions(HttpServletRequest requete,
                                                              @RequestParam(required = false) String saisie) {
        return recherche.suggerer(contexte(requete), saisie);
    }

    @GetMapping("/recherche")
    public Page<RechercherDesUsagers.VueResultat> rechercher(
            HttpServletRequest requete, @RequestParam(required = false) String nom,
            @RequestParam(required = false) String prenom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateDeNaissance,
            @RequestParam(required = false) String nam, @RequestParam(required = false) String numeroDeDossier,
            @RequestParam(required = false) String adresse, @RequestParam(required = false) String identifiantSource,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "25") int taille) {
        return recherche.rechercher(contexte(requete), new RechercherDesUsagers.CommandeRecherche(nom, prenom,
                dateDeNaissance, nam, numeroDeDossier, adresse, identifiantSource), new Pagination(page, taille));
    }

    @GetMapping("/{identifiant}/fiche")
    public GererLaFicheUsager.VueFiche consulter(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return fiche.consulter(contexte(requete), new IdentifiantUsager(identifiant));
    }

    @PutMapping("/{identifiant}/fiche")
    public GererLaFicheUsager.VueFiche modifier(HttpServletRequest requete, @PathVariable UUID identifiant,
                                                @RequestBody GererLaFicheUsager.CommandeFiche commande) {
        return fiche.modifier(contexte(requete), new IdentifiantUsager(identifiant), commande);
    }

    /**
     * Le NAM entier, sur demande expresse. Un POST et non un GET : la demande laisse une trace au journal, et ni un
     * préchargement ni une relecture de cache ne doivent pouvoir la produire à la place de la personne.
     */
    @PostMapping("/{identifiant}/fiche/affichage-du-nam")
    public AfficherLeNam.VueNam afficherLeNam(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return affichageDuNam.afficher(contexte(requete), new IdentifiantUsager(identifiant));
    }

    @GetMapping("/{identifiant}/fiche/historique")
    public List<GererLaFicheUsager.VueVersion> historique(HttpServletRequest requete, @PathVariable UUID identifiant) {
        return fiche.historique(contexte(requete), new IdentifiantUsager(identifiant));
    }

    /** En vigueur aujourd'hui par défaut; toutes, retirées et échues comprises, sur demande. */
    @GetMapping("/{identifiant}/consignes-de-securite")
    public List<GererLesConsignesDeSecurite.VueConsigne> consignes(HttpServletRequest requete,
                                                                   @PathVariable UUID identifiant,
                                                                   @RequestParam(defaultValue = "false") boolean toutes) {
        IdentifiantUsager usager = new IdentifiantUsager(identifiant);
        return toutes ? consignes.toutes(contexte(requete), usager) : consignes.enVigueur(contexte(requete), usager);
    }

    @PostMapping("/{identifiant}/consignes-de-securite")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesConsignesDeSecurite.VueConsigne consigner(
            HttpServletRequest requete, @PathVariable UUID identifiant,
            @RequestBody GererLesConsignesDeSecurite.CommandeConsigne commande) {
        return consignes.consigner(contexte(requete), new IdentifiantUsager(identifiant), commande);
    }

    @PostMapping("/{identifiant}/consignes-de-securite/{consigne}/retrait")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete, @PathVariable UUID identifiant, @PathVariable UUID consigne,
                        @RequestBody DemandeRetrait demande) {
        consignes.retirer(contexte(requete), new IdentifiantUsager(identifiant), consigne, demande.motif());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
