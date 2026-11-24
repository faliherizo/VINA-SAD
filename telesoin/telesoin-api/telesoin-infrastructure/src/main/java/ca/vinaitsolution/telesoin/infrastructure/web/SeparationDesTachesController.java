package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles;
import ca.vinaitsolution.telesoin.application.identite.ExporterLaMatriceDesRoles.VueMatrice;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches;
import ca.vinaitsolution.telesoin.application.identite.GererLaSeparationDesTaches.VueIncompatibilite;
import ca.vinaitsolution.telesoin.domain.identite.IncompatibiliteDePermissions.Paire;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Writer;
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
 * Critère 18.8 (ADR-0082) — séparation des tâches entre permissions, et matrice des rôles exportable, sous
 * l'adresse des rôles dont elles relèvent.
 */
@RestController
@RequestMapping("/api/administration/roles")
public class SeparationDesTachesController {

    private final GererLaSeparationDesTaches separation;
    private final ExporterLaMatriceDesRoles matrice;
    private final FournisseurContexte fournisseurContexte;

    public SeparationDesTachesController(GererLaSeparationDesTaches separation, ExporterLaMatriceDesRoles matrice,
                                         FournisseurContexte fournisseurContexte) {
        this.separation = separation;
        this.matrice = matrice;
        this.fournisseurContexte = fournisseurContexte;
    }

    /** Deux permissions qu'une même personne ne pourra plus détenir ensemble, et pourquoi. */
    public record DemandeDIncompatibilite(String une, String autre, String motif) {

        Paire versPaire() {
            return new Paire(une, autre, motif);
        }
    }

    @GetMapping("/incompatibilites")
    public List<VueIncompatibilite> lister(HttpServletRequest requete) {
        return separation.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/incompatibilites")
    @ResponseStatus(HttpStatus.CREATED)
    public VueIncompatibilite declarer(HttpServletRequest requete, @RequestBody DemandeDIncompatibilite demande) {
        return separation.declarer(fournisseurContexte.depuis(requete), demande.versPaire());
    }

    @PostMapping("/incompatibilites/{id}/levee")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void lever(HttpServletRequest requete, @PathVariable UUID id) {
        separation.lever(fournisseurContexte.depuis(requete), id);
    }

    /** La matrice rôles × permissions, en CSV (RFC 4180) : une ligne par permission, une colonne par rôle. */
    @GetMapping(value = "/matrice", produces = "text/csv;charset=UTF-8")
    public void exporterLaMatrice(HttpServletRequest requete, HttpServletResponse reponse) throws IOException {
        VueMatrice vue = matrice.exporter(fournisseurContexte.depuis(requete));
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition", "attachment; filename=\"matrice-des-roles.csv\"");
        Writer sortie = reponse.getWriter();
        sortie.write(CsvSimple.ligne(vue.entete()));
        for (List<String> ligne : vue.lignes()) {
            sortie.write(CsvSimple.ligne(ligne));
        }
        sortie.flush();
    }
}
