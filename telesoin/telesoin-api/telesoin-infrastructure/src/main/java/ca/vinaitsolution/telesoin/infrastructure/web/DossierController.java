package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.dossier.ConsulterDossierUsager;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dossier de télésuivi d'un usager : tendances, adhésion et alertes récentes. */
@RestController
@RequestMapping("/api/usagers")
@PreAuthorize("hasAnyAuthority('ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE')")
public class DossierController {

    private final ConsulterDossierUsager consulterDossierUsager;
    private final FournisseurContexte fournisseurContexte;

    public DossierController(ConsulterDossierUsager consulterDossierUsager,
                             FournisseurContexte fournisseurContexte) {
        this.consulterDossierUsager = consulterDossierUsager;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/{identifiant}/dossier")
    public ConsulterDossierUsager.Dossier dossier(HttpServletRequest requete,
                                                  @PathVariable UUID identifiant) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulterDossierUsager.executer(contexte, new IdentifiantUsager(identifiant));
    }
}
