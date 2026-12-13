package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.FreinDesTentatives;
import ca.vinaitsolution.telesoin.application.usager.DeposerUneDemandeDAcces;
import ca.vinaitsolution.telesoin.application.usager.EtablissementsDesDemandesDAcces;
import ca.vinaitsolution.telesoin.application.usager.GererLesDemandesDAcces;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.usager.CourrielDeclare;
import ca.vinaitsolution.telesoin.domain.usager.DemandeDAccesAuPortail;
import ca.vinaitsolution.telesoin.domain.usager.IdentiteDeclaree;
import ca.vinaitsolution.telesoin.domain.usager.LangueDeLInvitation;
import ca.vinaitsolution.telesoin.infrastructure.securite.DefiAntiRobot;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Past;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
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
 * La demande d'accès au portail (US-650, ADR-0244). Trois adresses publiques — la liste des établissements, le défi
 * anti-robot, le dépôt — et la file de l'établissement pour le personnel.
 *
 * <p>Le dépôt répond <strong>toujours</strong> {@code 202} et le même accusé, qu'une fiche concorde, qu'elle ne
 * concorde pas, que le courriel diffère, que plusieurs fiches portent ce nom, que l'établissement soit inconnu ou que
 * le défi soit faux : seule la forme de la saisie peut être refusée ({@code 400}), et le frein ({@code 429}) ne compte
 * que les envois. Rien n'est lu du dossier pendant la requête; la concordance vient plus tard, hors d'elle.
 */
@RestController
@RequestMapping("/api/demandes-d-acces")
public class DemandesDAccesController {

    /** L'accusé, le même pour toute demande reçue. */
    static final Accuse RECUE = new Accuse("RECUE");

    /** Le compteur global du frein : une seule clé pour toutes les demandes de la plateforme. */
    static final String TOUTES_LES_DEMANDES = "demandes-d-acces:toutes";

    /**
     * Le préfixe des adresses comptées : le compteur est partagé avec le frein des connexions, et une demande d'accès
     * ne doit ni consommer ni subir le compte des connexions d'une même adresse (un CLSC derrière une seule adresse).
     */
    static final String PREFIXE_DES_ADRESSES = "demande-d-acces:";

    private final DeposerUneDemandeDAcces deposer;
    private final EtablissementsDesDemandesDAcces etablissements;
    private final GererLesDemandesDAcces gerer;
    private final Garde garde;
    private final FournisseurContexte fournisseurContexte;

    /** Ce qui garde la porte publique : le défi anti-robot et le frein des envois. */
    public record Garde(DefiAntiRobot defi, FreinDesTentatives frein) {
    }

    public DemandesDAccesController(DeposerUneDemandeDAcces deposer, EtablissementsDesDemandesDAcces etablissements,
                                    GererLesDemandesDAcces gerer,
                                    Garde garde,
                                    FournisseurContexte fournisseurContexte) {
        this.deposer = deposer;
        this.etablissements = etablissements;
        this.gerer = gerer;
        this.garde = garde;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'accusé de réception d'une demande. */
    public record Accuse(String statut) {
    }

    /**
     * Ce que l'usager saisit, l'établissement choisi, l'accord explicite (obligatoire), et la réponse au défi. Le champ
     * {@code siteWeb} est le piège : un humain ne le voit pas.
     */
    public record DemandePublique(@NotBlank @Size(max = 32) String etablissement,
                                  @NotBlank @Size(max = 100) String prenom, @NotBlank @Size(max = 100) String nom,
                                  @NotNull @Past LocalDate dateDeNaissance,
                                  @NotBlank @Email @Size(max = 254) String courriel,
                                  @NotNull @AssertTrue Boolean accord,
                                  @Pattern(regexp = "(?i)(fr|en)(-CA)?") String langue,
                                  @NotBlank @Size(max = 256) String defi, @NotBlank @Size(max = 20) String preuve,
                                  @Size(max = 256) String siteWeb) {

        DemandeDAccesAuPortail.Saisie saisie() {
            return new DemandeDAccesAuPortail.Saisie(new IdentiteDeclaree(prenom, nom, dateDeNaissance),
                    new CourrielDeclare(courriel), LangueDeLInvitation.depuisEtiquette(langue));
        }

        /** Masqué : ni nom, ni date, ni courriel dans un journal ou une trace d'exception. */
        @Override
        public String toString() {
            return "DemandePublique[masquée]";
        }
    }

    /** La fiche que l'intervenante rapproche de la demande. */
    public record Rapprochement(@NotNull UUID usager) {
    }

    /** Le motif d'un rejet. */
    public record Rejet(@NotBlank @Size(max = 500) String motif) {
    }

    @GetMapping("/etablissements")
    public List<EtablissementsDesDemandesDAcces.VueEtablissement> etablissements() {
        return etablissements.enService();
    }

    @GetMapping("/defi")
    public DefiAntiRobot.Defi defi() {
        return garde.defi().emettre();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Accuse deposer(HttpServletRequest requete, @Valid @RequestBody DemandePublique demande) {
        garde.frein().exiger(PREFIXE_DES_ADRESSES + requete.getRemoteAddr(), TOUTES_LES_DEMANDES);
        DemandeDAccesAuPortail.Saisie saisie = demande.saisie();
        if (garde.defi().admet(demande.defi(), demande.preuve(), demande.siteWeb())) {
            etablissements.enServiceSous(demande.etablissement()).ifPresent(etablissement ->
                    deposer.deposer(ContexteAutorisation.systeme(etablissement), saisie));
        }
        return RECUE;
    }

    @GetMapping("/file")
    public Page<GererLesDemandesDAcces.VueDemande> file(HttpServletRequest requete,
                                                        @RequestParam(defaultValue = "0") int page,
                                                        @RequestParam(defaultValue = "25") int taille) {
        return gerer.consulter(fournisseurContexte.depuis(requete), new Pagination(page, taille));
    }

    @PostMapping("/{identifiant}/acceptation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void accepter(HttpServletRequest requete, @PathVariable UUID identifiant,
                         @Valid @RequestBody Rapprochement rapprochement) {
        gerer.accepter(fournisseurContexte.depuis(requete), new IdentifiantUsager(rapprochement.usager()), identifiant);
    }

    @PostMapping("/{identifiant}/rejet")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void rejeter(HttpServletRequest requete, @PathVariable UUID identifiant, @Valid @RequestBody Rejet rejet) {
        gerer.rejeter(fournisseurContexte.depuis(requete), identifiant, rejet.motif());
    }
}
