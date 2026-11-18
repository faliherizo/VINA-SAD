package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.modele.GererLesModeles;
import ca.vinaitsolution.telesoin.application.modele.InscrireSelonUnModele;
import ca.vinaitsolution.telesoin.application.tenant.GererLesEtablissements;
import ca.vinaitsolution.telesoin.domain.plateforme.ModeleDeParametrage;
import ca.vinaitsolution.telesoin.domain.plateforme.RapportDApplication;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** US-106 — modèles de paramétrage : capture, application, inscription selon un modèle, rapports. */
@RestController
public class ModelesController {

    private final GererLesModeles gerer;
    private final InscrireSelonUnModele inscrireSelonUnModele;
    private final FournisseurContexte fournisseurContexte;

    public ModelesController(GererLesModeles gerer, InscrireSelonUnModele inscrireSelonUnModele,
                             FournisseurContexte fournisseurContexte) {
        this.gerer = gerer;
        this.inscrireSelonUnModele = inscrireSelonUnModele;
        this.fournisseurContexte = fournisseurContexte;
    }

    /**
     * Inscrit un établissement et lui applique ce modèle (DYN-06). Les mêmes contraintes de code et
     * de nom qu'à l'inscription simple s'appliquent, à la même frontière.
     */
    @PostMapping("/api/exploitation/modeles-de-parametrage/{modele}/inscriptions")
    @ResponseStatus(HttpStatus.CREATED)
    public InscrireSelonUnModele.Inscrit inscrire(HttpServletRequest requete, @PathVariable String modele,
                                                  @Valid @RequestBody EtablissementController.DemandeInscription demande) {
        return inscrireSelonUnModele.inscrire(fournisseurContexte.depuis(requete),
                new GererLesEtablissements.Inscription(demande.code(), demande.nom(), demande.enPreparation()), modele);
    }

    /** Capture du paramétrage d'un établissement existant. */
    public record DemandeDeCapture(String code, String libelle, String depuis) {
    }

    @GetMapping("/api/exploitation/modeles-de-parametrage")
    public List<ModeleDeParametrage> lister(HttpServletRequest requete) {
        return gerer.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/api/exploitation/modeles-de-parametrage")
    @ResponseStatus(HttpStatus.CREATED)
    public ModeleDeParametrage capturer(HttpServletRequest requete, @RequestBody DemandeDeCapture demande) {
        return gerer.capturer(fournisseurContexte.depuis(requete), demande.code(), demande.libelle(), demande.depuis());
    }

    @PostMapping("/api/exploitation/etablissements/{code}/modeles-de-parametrage/{modele}/application")
    public RapportDApplication appliquer(HttpServletRequest requete, @PathVariable String code,
                                         @PathVariable String modele,
                                         @RequestParam(defaultValue = "false") boolean aligner) {
        return gerer.appliquer(fournisseurContexte.depuis(requete), code, modele, aligner);
    }

    @GetMapping("/api/exploitation/etablissements/{code}/modeles-de-parametrage/rapports")
    public List<RapportDApplication> rapports(HttpServletRequest requete, @PathVariable String code) {
        return gerer.rapportsDe(fournisseurContexte.depuis(requete), code);
    }
}
