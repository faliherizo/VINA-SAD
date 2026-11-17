package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.donnees.ExporterLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.GererLesDemandesDeTransmission;
import ca.vinaitsolution.telesoin.application.donnees.VueDemande;
import ca.vinaitsolution.telesoin.application.donnees.VuePaquet;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S03, FONC-S04, FONC-T07 — données de l'établissement : export complet, preuves des paquets
 * produits, registre des demandes de transmission de l'organisme.
 *
 * <p>L'export est écrit directement dans la réponse, sur le fil de la requête, comme celui du
 * journal. L'accès et la demande visée sont vérifiés <em>avant</em> le premier octet : un refus
 * reste alors une réponse 403 ou 422 lisible, non une archive interrompue.
 */
@RestController
@RequestMapping("/api/administration/donnees")
public class DonneesDeLEtablissementController {

    private final ExporterLesDonnees exporter;
    private final GererLesDemandesDeTransmission demandes;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public DonneesDeLEtablissementController(ExporterLesDonnees exporter, GererLesDemandesDeTransmission demandes,
                                             FournisseurContexte fournisseurContexte, Clock horloge,
                                             @Value("${telesoin.fuseau-horaire:America/Toronto}") ZoneId fuseau) {
        this.exporter = exporter;
        this.demandes = demandes;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge.withZone(fuseau);
    }

    public record NouvelleDemande(String objet, LocalDate recueLe, LocalDate echeance) {
    }

    @GetMapping("/export")
    public void exporter(HttpServletRequest requete, HttpServletResponse reponse,
                         @RequestParam(required = false) UUID demande) throws IOException {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        Optional<UUID> visee = Optional.ofNullable(demande);
        exporter.verifier(contexte, visee);

        reponse.setContentType("application/zip");
        reponse.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"donnees-%s-%s.zip\""
                .formatted(contexte.etablissement().code(), LocalDate.now(horloge)));
        reponse.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        exporter.executer(contexte, visee, reponse.getOutputStream());
        reponse.flushBuffer();
    }

    @GetMapping("/paquets")
    public List<VuePaquet> paquets(HttpServletRequest requete) {
        return exporter.lister(fournisseurContexte.depuis(requete));
    }

    @GetMapping("/demandes")
    public List<VueDemande> demandes(HttpServletRequest requete) {
        return demandes.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/demandes")
    @ResponseStatus(HttpStatus.CREATED)
    public VueDemande consigner(HttpServletRequest requete, @RequestBody NouvelleDemande nouvelle) {
        return demandes.consigner(fournisseurContexte.depuis(requete),
                new TermesDeLaDemande(nouvelle.objet(), nouvelle.recueLe(), nouvelle.echeance()));
    }
}
