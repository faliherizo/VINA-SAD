package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes;
import ca.vinaitsolution.telesoin.application.identite.DeciderDesRolesProposes.VueProposition;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes.Declaration;
import ca.vinaitsolution.telesoin.application.identite.GererLesCorrespondancesDeGroupes.VueCorrespondance;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Critère 18.8 (ADR-0249) — les groupes du fournisseur d'identités qui proposent des rôles, et les propositions en
 * attente de décision, sous l'adresse des rôles dont elles relèvent.
 */
@RestController
@RequestMapping("/api/administration/roles")
public class GroupesDuFournisseurController {

    private final GererLesCorrespondancesDeGroupes correspondances;
    private final DeciderDesRolesProposes propositions;
    private final FournisseurContexte fournisseurContexte;

    public GroupesDuFournisseurController(GererLesCorrespondancesDeGroupes correspondances,
                                          DeciderDesRolesProposes propositions,
                                          FournisseurContexte fournisseurContexte) {
        this.correspondances = correspondances;
        this.propositions = propositions;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping("/groupes-du-fournisseur")
    public List<VueCorrespondance> correspondances(HttpServletRequest requete) {
        return correspondances.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/groupes-du-fournisseur")
    @ResponseStatus(HttpStatus.CREATED)
    public VueCorrespondance declarer(HttpServletRequest requete, @RequestBody Declaration declaration) {
        return correspondances.declarer(fournisseurContexte.depuis(requete), declaration);
    }

    @PostMapping("/groupes-du-fournisseur/{id}/retrait")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirer(HttpServletRequest requete, @PathVariable UUID id) {
        correspondances.retirer(fournisseurContexte.depuis(requete), id);
    }

    @GetMapping("/propositions")
    public List<VueProposition> propositions(HttpServletRequest requete) {
        return propositions.enAttente(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/propositions/{id}/confirmation")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmer(HttpServletRequest requete, @PathVariable UUID id) {
        propositions.confirmer(fournisseurContexte.depuis(requete), id);
    }

    @PostMapping("/propositions/{id}/refus")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void refuser(HttpServletRequest requete, @PathVariable UUID id) {
        propositions.refuser(fournisseurContexte.depuis(requete), id);
    }
}
