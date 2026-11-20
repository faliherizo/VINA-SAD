package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeEntente;
import ca.vinaitsolution.telesoin.application.partenaire.CommandesDuRepertoire.CommandeFiche;
import ca.vinaitsolution.telesoin.application.partenaire.GererLeRepertoireDesPartenaires;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VueDetailDuPartenaire;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPartenaires.VuePartenaire;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Répertoire des partenaires et prestataires : fiches en versions, ententes de base, comptes rattachés
 * (critères 8.1 à 8.3 du Devis, ADR-0047). Droits dans le cas d'utilisation; saisies validées par le domaine.
 */
@RestController
@RequestMapping("/api/partenaires")
public class PartenairesController {

    private final GererLeRepertoireDesPartenaires repertoire;
    private final FournisseurContexte fournisseurContexte;

    public PartenairesController(GererLeRepertoireDesPartenaires repertoire, FournisseurContexte fournisseurContexte) {
        this.repertoire = repertoire;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeCompte(String compte) {
    }

    public record DemandeMotif(String motif) {
    }

    @GetMapping
    public List<VuePartenaire> lister(HttpServletRequest requete) {
        return repertoire.lister(contexte(requete));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public VueDetailDuPartenaire inscrire(HttpServletRequest requete, @RequestBody CommandeFiche fiche) {
        return repertoire.inscrire(contexte(requete), fiche);
    }

    @GetMapping("/{partenaire}")
    public VueDetailDuPartenaire consulter(HttpServletRequest requete, @PathVariable String partenaire) {
        return repertoire.consulter(contexte(requete), partenaire);
    }

    /** Une nouvelle version de la fiche : modifier, suspendre ou réactiver. */
    @PostMapping("/{partenaire}/versions")
    public VueDetailDuPartenaire modifier(HttpServletRequest requete, @PathVariable String partenaire,
                                         @RequestBody CommandeFiche fiche) {
        return repertoire.modifier(contexte(requete), partenaire, fiche);
    }

    @PostMapping("/{partenaire}/ententes")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDetailDuPartenaire inscrireUneEntente(HttpServletRequest requete, @PathVariable String partenaire,
                                                    @RequestBody CommandeEntente entente) {
        return repertoire.inscrireUneEntente(contexte(requete), partenaire, entente);
    }

    @PostMapping("/{partenaire}/comptes")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDetailDuPartenaire rattacher(HttpServletRequest requete, @PathVariable String partenaire,
                                          @RequestBody DemandeCompte demande) {
        return repertoire.rattacher(contexte(requete), partenaire, demande.compte());
    }

    @PostMapping("/{partenaire}/comptes/{rattachement}/retrait")
    public VueDetailDuPartenaire retirer(HttpServletRequest requete, @PathVariable String partenaire,
                                        @PathVariable String rattachement, @RequestBody DemandeMotif demande) {
        return repertoire.retirer(contexte(requete), partenaire, rattachement, demande.motif());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
