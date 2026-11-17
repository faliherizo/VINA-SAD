package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.plateforme.CalculerLaNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** US-105 — écrans que la personne connectée peut ouvrir, sur le web ou sur mobile. */
@RestController
@RequestMapping("/api/navigation")
public class NavigationController {

    private final CalculerLaNavigation calculer;
    private final FournisseurContexte fournisseurContexte;

    public NavigationController(CalculerLaNavigation calculer, FournisseurContexte fournisseurContexte) {
        this.calculer = calculer;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public List<CalculerLaNavigation.VueEcran> ecrans(
            @RequestParam(name = "surface", defaultValue = "WEB") Surface surface,
            HttpServletRequest requete) {
        return calculer.executer(fournisseurContexte.depuis(requete), surface);
    }
}
