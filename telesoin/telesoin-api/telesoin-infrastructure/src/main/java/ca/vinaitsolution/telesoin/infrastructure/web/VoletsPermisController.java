package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.sante.ConsulterLesVoletsPermis;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Les volets du dossier de santé que la personne connectée peut écrire (Devis 4.1, US-452) : l'écran du
 * dossier n'offre que ceux-là. Chaque écriture reste vérifiée au serveur par son cas d'utilisation.
 */
@RestController
public class VoletsPermisController {

    private final ConsulterLesVoletsPermis voletsPermis;
    private final FournisseurContexte fournisseurContexte;

    public VoletsPermisController(ConsulterLesVoletsPermis voletsPermis, FournisseurContexte fournisseurContexte) {
        this.voletsPermis = voletsPermis;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/api/sante/volets-permis")
    public ConsulterLesVoletsPermis.VoletsPermis voletsPermis(HttpServletRequest requete) {
        return voletsPermis.executer(fournisseurContexte.depuis(requete));
    }
}
