package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.intervention.BrouillonATerminer;
import ca.vinaitsolution.telesoin.application.intervention.LireMesBrouillons;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Mes brouillons à terminer, tous usagers confondus (US-573, maquette E01, Q-E01-1; ADR-0181, note 6) : seul ajout
 * d'API de l'accueil par rôle. Une lecture, sans paramètre : l'auteur est la personne connectée, l'établissement
 * celui de sa session. Chaque ligne nomme le brouillon et son usager; le contenu reste dans le dossier.
 */
@RestController
@RequestMapping("/api/interventions/brouillons")
public class MesBrouillonsController {

    private final LireMesBrouillons lire;
    private final FournisseurContexte fournisseurContexte;

    public MesBrouillonsController(LireMesBrouillons lire, FournisseurContexte fournisseurContexte) {
        this.lire = lire;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Un brouillon à reprendre : sa nature (NOTE, FORMULAIRE), son usager et son dernier enregistrement. */
    public record VueBrouillonATerminer(String identifiant, String nature, String usager, String nomDeLUsager,
                                        String libelle, Instant modifieA) {
    }

    @GetMapping("/miens")
    public List<VueBrouillonATerminer> brouillonsATerminer(HttpServletRequest requete) {
        return lire.lire(fournisseurContexte.depuis(requete)).stream().map(MesBrouillonsController::vue).toList();
    }

    private static VueBrouillonATerminer vue(BrouillonATerminer brouillon) {
        return new VueBrouillonATerminer(brouillon.identifiant().toString(), brouillon.nature().name(),
                brouillon.usager().valeur().toString(), brouillon.nomDeLUsager(), brouillon.libelle(),
                brouillon.modifieA());
    }
}
