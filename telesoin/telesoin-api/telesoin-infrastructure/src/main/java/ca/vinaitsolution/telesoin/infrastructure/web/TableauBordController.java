package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.cohorte.ConsulterCohorte;
import ca.vinaitsolution.telesoin.application.tableaubord.ConsulterFileAlertes;
import ca.vinaitsolution.telesoin.application.volumetrie.ConsulterVolumetrie;
import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.suivi.CritereCohorte;
import ca.vinaitsolution.telesoin.domain.suivi.EtatSuivi;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Tableau de bord populationnel : file d'alertes, cohorte et volumétrie.
 *
 * <p>Toutes les listes sont paginées. Le client transmet {@code page} et {@code taille} ; la taille
 * est plafonnée par le domaine, de sorte qu'une adresse trafiquée ne puisse pas demander la cohorte
 * entière en une requête.
 */
@RestController
@RequestMapping("/api/tableau-bord")
public class TableauBordController {

    private final ConsulterFileAlertes consulterFileAlertes;
    private final ConsulterCohorte consulterCohorte;
    private final ConsulterVolumetrie consulterVolumetrie;
    private final FournisseurContexte fournisseurContexte;

    public TableauBordController(ConsulterFileAlertes consulterFileAlertes,
                                 ConsulterCohorte consulterCohorte,
                                 ConsulterVolumetrie consulterVolumetrie,
                                 FournisseurContexte fournisseurContexte) {
        this.consulterFileAlertes = consulterFileAlertes;
        this.consulterCohorte = consulterCohorte;
        this.consulterVolumetrie = consulterVolumetrie;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/alertes")
    public ConsulterFileAlertes.FileAlertes file(
            HttpServletRequest requete,
            @RequestParam(required = false) Set<NiveauAlerte> niveaux,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulterFileAlertes.executer(contexte, niveaux, Pagination.de(page, taille));
    }

    @GetMapping("/usagers/{identifiantUsager}/alertes")
    public List<ConsulterFileAlertes.LigneFile> parUsager(HttpServletRequest requete,
                                                          @PathVariable UUID identifiantUsager,
                                                          @RequestParam(defaultValue = "50") int limite) {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        return consulterFileAlertes.parUsager(contexte, new IdentifiantUsager(identifiantUsager), limite);
    }

    /**
     * Cohorte suivie : recherche (nom, identifiant ou protocole), filtrage par état et par protocole, parcours
     * paginé.
     */
    @GetMapping("/cohorte")
    public Page<ConsulterCohorte.LigneCohorte> cohorte(
            HttpServletRequest requete,
            @RequestParam(required = false) String terme,
            @RequestParam(required = false) Set<EtatSuivi> etats,
            @RequestParam(required = false) String protocole,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {

        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        CritereCohorte criteres = etats == null || etats.isEmpty()
                ? new CritereCohorte(terme, CritereCohorte.enCours().etats(), protocole)
                : new CritereCohorte(terme, etats, protocole);

        return consulterCohorte.executer(contexte, criteres, Pagination.de(page, taille));
    }

    /**
     * Suggestions du sélecteur d'usager (US-635, ADR-0239) : dès trois caractères, dix usagers suivis au plus, dans la
     * portée de la personne. Une saisie plus courte ne rend rien.
     */
    @GetMapping("/cohorte/suggestions")
    public List<ConsulterCohorte.LigneCohorte> suggestions(HttpServletRequest requete,
                                                           @RequestParam(required = false) String saisie) {
        return consulterCohorte.suggerer(fournisseurContexte.depuis(requete), saisie);
    }

    @GetMapping("/volumetrie")
    public ConsulterVolumetrie.Volumetrie volumetrie(HttpServletRequest requete) {
        return consulterVolumetrie.executer(fournisseurContexte.depuis(requete));
    }
}
