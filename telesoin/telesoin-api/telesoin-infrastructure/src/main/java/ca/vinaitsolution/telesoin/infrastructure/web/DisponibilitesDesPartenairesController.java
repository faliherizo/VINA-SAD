package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.partenaire.DisponibilitesDesPartenaires;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les disponibilités des partenaires (critère 8.4; ADR-0077) : déclarées depuis le portail, lues au répertoire par
 * l'établissement.
 */
@RestController
public class DisponibilitesDesPartenairesController {

    private final DisponibilitesDesPartenaires disponibilites;
    private final FournisseurContexte fournisseurContexte;

    public DisponibilitesDesPartenairesController(DisponibilitesDesPartenaires disponibilites,
                                                  FournisseurContexte fournisseurContexte) {
        this.disponibilites = disponibilites;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Une période, ses places et une précision facultative. */
    public record DemandeDisponibilite(LocalDate du, LocalDate au, Integer places, @Size(max = 500) String precision) {
    }

    @GetMapping("/api/portail-partenaire/disponibilites")
    public DisponibilitesDesPartenaires.VueDisponibilites mesDisponibilites(HttpServletRequest requete) {
        return disponibilites.mesDisponibilites(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/api/portail-partenaire/disponibilites")
    @ResponseStatus(HttpStatus.CREATED)
    public DisponibilitesDesPartenaires.VueDisponibilites declarer(HttpServletRequest requete,
                                                                   @RequestBody DemandeDisponibilite demande) {
        return disponibilites.declarer(fournisseurContexte.depuis(requete),
                new DisponibilitesDesPartenaires.CommandeDisponibilite(demande.du(), demande.au(), demande.places(),
                        demande.precision()));
    }

    @GetMapping("/api/partenaires/{partenaire}/disponibilites")
    public DisponibilitesDesPartenaires.VueDisponibilites duPartenaire(HttpServletRequest requete,
                                                                       @PathVariable String partenaire) {
        return disponibilites.duPartenaire(fournisseurContexte.depuis(requete), partenaire);
    }
}
