package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.GererLesParametres;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** US-205 — paramètres de l'établissement, datés. */
@RestController
@RequestMapping("/api/administration/parametres")
public class ParametresController {

    private final GererLesParametres gerer;
    private final FournisseurContexte fournisseurContexte;

    public ParametresController(GererLesParametres gerer, FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Date d'effet facultative : aujourd'hui si elle est omise. */
    public record DemandeDeValeur(String valeur, LocalDate effectifDu) {
    }

    @GetMapping
    public List<GererLesParametres.VueModule> lister(HttpServletRequest requete) {
        return gerer.lister(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/{module}/{cle}")
    public GererLesParametres.VueValeur fixer(HttpServletRequest requete, @PathVariable String module,
                                              @PathVariable String cle, @RequestBody DemandeDeValeur demande) {
        return gerer.fixer(fournisseurContexte.depuis(requete), module, cle, demande.valeur(), demande.effectifDu());
    }
}
