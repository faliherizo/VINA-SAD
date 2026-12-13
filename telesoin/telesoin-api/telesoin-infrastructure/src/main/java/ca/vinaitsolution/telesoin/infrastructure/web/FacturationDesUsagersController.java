package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.facturationusagers.FacturationDeLEtablissement;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuMoisClos;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuReleve;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * US-630 — la facturation des usagers vue par l'organisme : ses relevés mensuels, le détail pseudonymisé de ses
 * usagers facturés et ses exports. Toujours l'établissement de la session, jamais un autre (ADR-0250).
 */
@RestController
@RequestMapping("/api/facturation-des-usagers/releves")
public class FacturationDesUsagersController {

    private final FacturationDeLEtablissement facturation;
    private final FournisseurContexte contexte;

    public FacturationDesUsagersController(FacturationDeLEtablissement facturation, FournisseurContexte contexte) {
        this.facturation = facturation;
        this.contexte = contexte;
    }

    @GetMapping
    public List<VueDuMoisClos> historique(HttpServletRequest requete) {
        return facturation.historique(contexte.depuis(requete));
    }

    @GetMapping("/{mois}")
    public VueDuReleve releve(HttpServletRequest requete, @PathVariable String mois) {
        return facturation.releve(contexte.depuis(requete), mois);
    }

    @GetMapping("/{mois}/lignes")
    public Page<VueDeLigne> lignes(HttpServletRequest requete, @PathVariable String mois,
                                   @RequestParam(required = false) Integer page,
                                   @RequestParam(required = false) Integer taille) {
        return facturation.lignes(contexte.depuis(requete), mois, Pagination.de(page, taille));
    }

    @GetMapping("/{mois}/export")
    public ResponseEntity<byte[]> exporter(HttpServletRequest requete, @PathVariable String mois,
                                           @RequestParam FormatDExport format,
                                           @RequestHeader(name = "Accept-Language", required = false) String langue) {
        return ReponseDeReleve.de(facturation.exporter(contexte.depuis(requete), mois, format,
                LangueDeLibelle.depuisEtiquette(langue)));
    }
}
