package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.analytique.GererLesComptesDeLecture;
import ca.vinaitsolution.telesoin.domain.analytique.CompteDeLecture;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Comptes PostgreSQL de lecture analytique, tenus par l'exploitation (critère 11.3 du Devis, ADR-0098).
 *
 * <p>Sous {@code /api/exploitation}, réservé au super-administrateur par la porte du transport comme par le cas
 * d'utilisation. La réponse à l'ouverture porte le mot de passe, une seule fois, et ne se met jamais en cache.
 */
@RestController
@RequestMapping("/api/exploitation")
public class ComptesDeLectureAnalytiqueController {

    private final GererLesComptesDeLecture comptes;
    private final FournisseurContexte fournisseurContexte;

    public ComptesDeLectureAnalytiqueController(GererLesComptesDeLecture comptes,
                                                FournisseurContexte fournisseurContexte) {
        this.comptes = comptes;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** L'usage du compte, qui le nomme : « powerbi », « entrepot »… */
    public record Ouverture(@NotBlank @Size(max = 40) String usage) {
    }

    public record Compte(String nom, String etablissement, String accordePar, Instant accordeLe, String revoquePar,
                         Instant revoqueLe, boolean actif) {

        static Compte de(CompteDeLecture compte) {
            return new Compte(compte.nom().valeur(), compte.etablissement().code(), compte.accordePar(),
                    compte.accordeLe(), compte.revoquePar(), compte.revoqueLe(), compte.estActif());
        }
    }

    /** Le compte ouvert, son mot de passe à remettre une fois, et ce qu'il faut pour s'y brancher. */
    public record CompteOuvert(Compte compte, String motDePasse, String schema, String flux) {
    }

    @GetMapping("/lecture-analytique/comptes")
    public List<Compte> lister(HttpServletRequest requete) {
        return comptes.lister(fournisseurContexte.depuis(requete)).stream().map(Compte::de).toList();
    }

    @PostMapping("/etablissements/{code}/lecture-analytique")
    public ResponseEntity<CompteOuvert> ouvrir(HttpServletRequest requete, @PathVariable String code,
                                               @Valid @RequestBody Ouverture ouverture) {
        GererLesComptesDeLecture.CompteOuvert ouvert = comptes.ouvrir(fournisseurContexte.depuis(requete), code,
                ouverture.usage());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(new CompteOuvert(Compte.de(ouvert.compte()), ouvert.motDePasse().valeur(), "analytique",
                        FluxAnalytiqueODataController.RACINE));
    }

    @PostMapping("/etablissements/{code}/lecture-analytique/{nom}/revocation")
    public Compte revoquer(HttpServletRequest requete, @PathVariable String code, @PathVariable String nom) {
        return Compte.de(comptes.revoquer(fournisseurContexte.depuis(requete), code, nom));
    }
}
