package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.donnees.ConduireLaFinDeContrat;
import ca.vinaitsolution.telesoin.application.donnees.VueFinDeContrat;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S05 — extraction de fin de contrat, conduite par l'exploitation : échéance, production du
 * paquet de réversibilité, consignation de sa remise.
 *
 * <p>Sous « /api/exploitation », comme le registre des établissements : c'est l'exploitant qui doit
 * l'extraction (Contrat 10.06), et l'établissement en clôture n'a plus de session. La production
 * s'écrit dans la réponse, comme l'export complet; elle est vérifiée avant le premier octet.
 */
@RestController
@RequestMapping("/api/exploitation/etablissements/{code}/fin-de-contrat")
public class FinDeContratController {

    private final ConduireLaFinDeContrat finDeContrat;
    private final FournisseurContexte fournisseurContexte;
    private final CalendrierDesEtablissements calendrier;

    public FinDeContratController(ConduireLaFinDeContrat finDeContrat, FournisseurContexte fournisseurContexte,
                                  CalendrierDesEtablissements calendrier) {
        this.finDeContrat = finDeContrat;
        this.fournisseurContexte = fournisseurContexte;
        this.calendrier = calendrier;
    }

    public record DemandeDeRemise(@NotNull(message = "Choisissez le paquet remis.") UUID paquet,
                                  @Size(max = 200, message = "Le moyen de remise tient en 200 caractères au plus.")
                                  String moyen) {
    }

    @GetMapping
    public VueFinDeContrat consulter(HttpServletRequest requete, @PathVariable String code) {
        return finDeContrat.consulter(fournisseurContexte.depuis(requete), code);
    }

    @GetMapping("/paquet")
    public void produire(HttpServletRequest requete, HttpServletResponse reponse, @PathVariable String code)
            throws IOException {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        finDeContrat.verifierLaProduction(contexte, code);

        reponse.setContentType("application/zip");
        // Le paquet porte la date du jour de l'établissement qui le reçoit (DYN-05).
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        reponse.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"fin-de-contrat-%s-%s.zip\""
                .formatted(etablissement.code(), calendrier.aujourdHui(etablissement)));
        reponse.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        finDeContrat.produire(contexte, code, reponse.getOutputStream());
        reponse.flushBuffer();
    }

    @PostMapping("/remise")
    public VueFinDeContrat remettre(HttpServletRequest requete, @PathVariable String code,
                                    @Valid @RequestBody DemandeDeRemise demande) {
        return finDeContrat.remettre(fournisseurContexte.depuis(requete), code,
                new ConduireLaFinDeContrat.RemiseDemandee(demande.paquet(), demande.moyen()));
    }
}
