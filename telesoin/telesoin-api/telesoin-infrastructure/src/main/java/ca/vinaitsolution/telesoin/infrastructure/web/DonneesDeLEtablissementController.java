package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.donnees.ExporterLesDonnees;
import ca.vinaitsolution.telesoin.application.donnees.GererLaCleDuDestinataire;
import ca.vinaitsolution.telesoin.application.donnees.GererLesDemandesDeTransmission;
import ca.vinaitsolution.telesoin.application.donnees.VueDemande;
import ca.vinaitsolution.telesoin.application.donnees.VueCleDuDestinataire;
import ca.vinaitsolution.telesoin.application.donnees.VuePaquet;
import ca.vinaitsolution.telesoin.domain.donnees.FormeDeLArchive;
import ca.vinaitsolution.telesoin.domain.donnees.TermesDeLaDemande;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * FONC-S03, FONC-S04, FONC-T07 — données de l'établissement : export complet, preuves des paquets
 * produits, registre des demandes de transmission de l'organisme; clé publique du destinataire pour laquelle
 * l'archive est chiffrée (Devis 20.2, ADR-0083).
 *
 * <p>L'export est écrit directement dans la réponse, sur le fil de la requête, comme celui du
 * journal. L'accès et la demande visée sont vérifiés <em>avant</em> le premier octet : un refus
 * reste alors une réponse 403 ou 422 lisible, non une archive interrompue.
 */
@RestController
@RequestMapping("/api/administration/donnees")
public class DonneesDeLEtablissementController {

    /** Borne de la clé reçue, à la frontière : celle du lecteur, 64 Kio (ADR-0083). */
    static final int TAILLE_MAXIMALE_DE_LA_CLE = 64 * 1024;

    private final ExporterLesDonnees exporter;
    private final GererLesDemandesDeTransmission demandes;
    private final GererLaCleDuDestinataire cleDuDestinataire;
    private final FournisseurContexte fournisseurContexte;
    private final CalendrierDesEtablissements calendrier;

    public DonneesDeLEtablissementController(ExporterLesDonnees exporter, GererLesDemandesDeTransmission demandes,
                                             GererLaCleDuDestinataire cleDuDestinataire,
                                             FournisseurContexte fournisseurContexte,
                                             CalendrierDesEtablissements calendrier) {
        this.exporter = exporter;
        this.demandes = demandes;
        this.cleDuDestinataire = cleDuDestinataire;
        this.fournisseurContexte = fournisseurContexte;
        this.calendrier = calendrier;
    }

    public record NouvelleDemande(String objet, LocalDate recueLe, LocalDate echeance) {
    }

    @GetMapping("/export")
    public void exporter(HttpServletRequest requete, HttpServletResponse reponse,
                         @RequestParam(required = false) UUID demande) throws IOException {
        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        Optional<UUID> visee = Optional.ofNullable(demande);
        FormeDeLArchive forme = exporter.verifier(contexte, visee);

        ReponseDArchive.preparer(reponse, forme, "donnees-%s-%s"
                .formatted(contexte.etablissement().code(), calendrier.aujourdHui(contexte.etablissement())));
        exporter.executer(contexte, visee, forme, reponse.getOutputStream());
        reponse.flushBuffer();
    }

    /** La clé publique OpenPGP du destinataire des exports, en armure ASCII (ADR-0083). */
    public record NouvelleCle(@NotBlank @Size(max = TAILLE_MAXIMALE_DE_LA_CLE) String armure) {
    }

    /** La clé en vigueur; 204 s'il n'y en a pas, et l'archive part alors en clair. */
    @GetMapping("/cle-du-destinataire")
    public ResponseEntity<VueCleDuDestinataire> cleDuDestinataire(HttpServletRequest requete) {
        return cleDuDestinataire.consulter(fournisseurContexte.depuis(requete)).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Enregistre la clé, ou remplace celle en vigueur. */
    @PutMapping("/cle-du-destinataire")
    public VueCleDuDestinataire enregistrerLaCle(HttpServletRequest requete, @Valid @RequestBody NouvelleCle nouvelle) {
        return cleDuDestinataire.enregistrer(fournisseurContexte.depuis(requete), nouvelle.armure());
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
