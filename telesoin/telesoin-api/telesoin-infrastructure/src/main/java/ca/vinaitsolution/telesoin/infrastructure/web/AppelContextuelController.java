package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.usager.OuvrirLeDossierEnContexte;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** L'appel contextuel depuis le DCI : le dossier de l'usager que désigne son NAM (critère 19.10, ADR-0066). */
@RestController
public class AppelContextuelController {

    private final OuvrirLeDossierEnContexte ouvrir;
    private final FournisseurContexte fournisseurContexte;

    public AppelContextuelController(OuvrirLeDossierEnContexte ouvrir, FournisseurContexte fournisseurContexte) {
        this.ouvrir = ouvrir;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/registre-usagers/contexte")
    public Map<String, String> ouvrir(HttpServletRequest requete, @RequestParam String nam) {
        return Map.of("identifiant", ouvrir.ouvrir(fournisseurContexte.depuis(requete), nam));
    }
}
