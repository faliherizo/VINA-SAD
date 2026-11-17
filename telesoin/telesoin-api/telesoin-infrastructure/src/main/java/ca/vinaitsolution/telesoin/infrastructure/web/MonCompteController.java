package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.compte.ConsulterMonCompte;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Ce que la plateforme sait de la personne connectée.
 *
 * <p>Ouvert à tout compte authentifié, quel que soit son rôle : c'est précisément l'écran d'un
 * usager ou d'un proche aidant, qui n'ont accès à presque rien d'autre. Il ne rend que ce qui
 * concerne l'appelant lui-même — jamais le compte d'un autre.
 */
@RestController
@RequestMapping("/api/mon-compte")
public class MonCompteController {

    private final ConsulterMonCompte consulterMonCompte;
    private final FournisseurContexte fournisseurContexte;

    public MonCompteController(ConsulterMonCompte consulterMonCompte,
                               FournisseurContexte fournisseurContexte) {
        this.consulterMonCompte = consulterMonCompte;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public ConsulterMonCompte.MonCompte monCompte(HttpServletRequest requete) {
        return consulterMonCompte.executer(fournisseurContexte.depuis(requete));
    }
}
