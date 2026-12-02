package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements;
import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements.VueDEnsemble;
import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements.VueIncident;
import ca.vinaitsolution.telesoin.application.exploitation.ConsulterLaVueDEnsembleDesEtablissements.VueLigne;
import ca.vinaitsolution.telesoin.domain.exploitation.FiltreDeLaVueDEnsemble;
import ca.vinaitsolution.telesoin.domain.tenant.EtatDuTenant;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Writer;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Devis 13.8, 13.2 (US-587, ADR-0190) — la vue d'ensemble des établissements, en lecture par l'exploitation, et son
 * export CSV aux mêmes filtres.
 */
@RestController
@RequestMapping("/api/exploitation/vue-d-ensemble")
public class VueDEnsembleDesEtablissementsController {

    /**
     * Colonnes de l'export : des clés stables, non des libellés — un tableur ou un script qui relit l'export ne doit
     * pas changer avec la langue de qui l'a demandé.
     */
    static final List<String> COLONNES = List.of("code", "nom", "etat", "licences_utilisees", "plafond_de_licences",
            "seuil_d_alerte", "licences_en_alerte", "modules_actifs", "administrateurs_actifs", "dernier_incident",
            "categorie_du_dernier_incident", "dernier_incident_ouvert_a", "dernier_incident_resolu");

    private final ConsulterLaVueDEnsembleDesEtablissements consulter;
    private final FournisseurContexte contexte;

    public VueDEnsembleDesEtablissementsController(ConsulterLaVueDEnsembleDesEtablissements consulter,
                                                   FournisseurContexte contexte) {
        this.consulter = consulter;
        this.contexte = contexte;
    }

    @GetMapping
    @Operation(summary = "Vue d'ensemble des établissements, pour l'exploitation",
            description = "Pour chaque établissement : état du cycle de vie, licences utilisées au regard du plafond "
                    + "du contrat (et alerte au seuil), modules hors du socle actifs aujourd'hui, nombre de comptes "
                    + "d'administration actifs, dernier incident (demande de soutien d'incident ou de sécurité). "
                    + "Filtres cumulables : etat (cycle de vie), recherche (code ou nom, 100 caractères au plus, sans "
                    + "égard à la casse ni aux accents), licencesEnAlerte, sansAdministrateurActif. Aucun quota par "
                    + "établissement n'existe : la vue n'en montre pas. Réservé à l'exploitation (403 sinon); la "
                    + "consultation est journalisée. 400 si l'état est inconnu; 422 si la recherche est trop longue.")
    public VueDEnsemble consulter(HttpServletRequest requete,
                                  @RequestParam(required = false) EtatDuTenant etat,
                                  @RequestParam(required = false) String recherche,
                                  @RequestParam(defaultValue = "false") boolean licencesEnAlerte,
                                  @RequestParam(defaultValue = "false") boolean sansAdministrateurActif) {
        return consulter.consulter(contexte.depuis(requete),
                new FiltreDeLaVueDEnsemble(Optional.ofNullable(etat), recherche, licencesEnAlerte,
                        sansAdministrateurActif));
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    @Operation(summary = "Vue d'ensemble des établissements, en CSV",
            description = "Les lignes que retiennent les mêmes filtres que la vue, en CSV (RFC 4180, CRLF), une ligne "
                    + "par établissement sous un en-tête de clés stables; les modules actifs séparés par « ; ». "
                    + "Réservé à l'exploitation (403 sinon); l'export est journalisé comme une consultation.")
    public void exporter(HttpServletRequest requete, HttpServletResponse reponse,
                         @RequestParam(required = false) EtatDuTenant etat,
                         @RequestParam(required = false) String recherche,
                         @RequestParam(defaultValue = "false") boolean licencesEnAlerte,
                         @RequestParam(defaultValue = "false") boolean sansAdministrateurActif) throws IOException {
        VueDEnsemble vue = consulter(requete, etat, recherche, licencesEnAlerte, sansAdministrateurActif);
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition", "attachment; filename=\"vue-d-ensemble-des-etablissements.csv\"");
        Writer sortie = reponse.getWriter();
        sortie.write(CsvSimple.ligne(COLONNES));
        for (VueLigne ligne : vue.lignes()) {
            sortie.write(CsvSimple.ligne(cellules(ligne)));
        }
        sortie.flush();
    }

    static List<String> cellules(VueLigne ligne) {
        Optional<VueIncident> incident = Optional.ofNullable(ligne.dernierIncident());
        return List.of(ligne.code(), ligne.nom(), ligne.etat(), String.valueOf(ligne.licences().utilisees()),
                texte(ligne.licences().plafond()), texte(ligne.licences().seuilDAlerte()),
                String.valueOf(ligne.licences().enAlerte()), String.join(";", ligne.modulesActifs()),
                String.valueOf(ligne.administrateursActifs()), incident.map(VueIncident::numero).orElse(""),
                incident.map(VueIncident::categorie).orElse(""),
                incident.map(trouve -> trouve.ouvertA().toString()).orElse(""),
                incident.map(trouve -> String.valueOf(trouve.resolu())).orElse(""));
    }

    private static String texte(Integer valeur) {
        return Objects.toString(valeur, "");
    }
}
