package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.rapport.ProduireUnRapport;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.Writer;
import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Production de rapports (section 8 de l'avis).
 *
 * <p>Le même résultat est servi en JSON pour l'écran et en CSV pour le tableur, depuis une seule
 * structure tabulaire : deux représentations d'un même rapport ne peuvent donc pas se contredire.
 */
@RestController
@RequestMapping("/api/rapports")
public class RapportController {

    private final ProduireUnRapport produireUnRapport;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public RapportController(ProduireUnRapport produireUnRapport,
                             FournisseurContexte fournisseurContexte, Clock horloge) {
        this.produireUnRapport = produireUnRapport;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge;
    }

    public record VueRapport(String code, String titre, String description, List<String> colonnes,
                             List<String> descriptionsColonnes, List<List<String>> lignes,
                             Instant debut, Instant fin, Instant produitA, boolean vide) {
    }

    @GetMapping
    public List<ProduireUnRapport.VueTypeRapport> catalogue(HttpServletRequest requete) {
        return produireUnRapport.catalogue(contexte(requete));
    }

    @GetMapping("/{code}")
    public VueRapport produire(HttpServletRequest requete, @PathVariable String code,
                               @RequestParam(required = false) Instant debut,
                               @RequestParam(required = false) Instant fin,
                               @RequestParam(required = false) Integer jours) {
        TypeRapport type = typeDepuis(code);
        Rapport rapport = produireUnRapport.executer(contexte(requete), type,
                portefeuille(debut, fin, jours));

        return new VueRapport(type.code(), type.titre(), type.description(),
                type.colonnes().stream().map(TypeRapport.ColonneRapport::nom).toList(),
                type.colonnes().stream().map(TypeRapport.ColonneRapport::description).toList(),
                rapport.lignes(), rapport.portefeuille().debut(), rapport.portefeuille().fin(),
                rapport.produitA(), rapport.estVide());
    }

    @GetMapping(value = "/{code}/csv", produces = "text/csv;charset=UTF-8")
    public void csv(HttpServletRequest requete, HttpServletResponse reponse,
                    @PathVariable String code,
                    @RequestParam(required = false) Instant debut,
                    @RequestParam(required = false) Instant fin,
                    @RequestParam(required = false) Integer jours) throws IOException {

        TypeRapport type = typeDepuis(code);
        Rapport rapport = produireUnRapport.executer(contexte(requete), type,
                portefeuille(debut, fin, jours));

        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition",
                "attachment; filename=\"rapport-%s.csv\"".formatted(type.code()));

        Writer sortie = reponse.getWriter();
        ecrireLigne(sortie, type.colonnes().stream().map(TypeRapport.ColonneRapport::nom).toList());
        for (List<String> ligne : rapport.lignes()) {
            ecrireLigne(sortie, ligne);
        }
        sortie.flush();
    }

    private static TypeRapport typeDepuis(String code) {
        return Arrays.stream(TypeRapport.values())
                .filter(type -> type.code().equalsIgnoreCase(code))
                .findFirst()
                .orElseThrow(() -> new RegleMetierViolee(
                        "Rapport inconnu : « %s ». Consultez /api/rapports pour le catalogue."
                                .formatted(code)));
    }

    /**
     * Les bornes explicites l'emportent sur le nombre de jours ; à défaut des deux, trente jours.
     * Aucun repli « depuis le début » : un rapport sans bornes ne se compare pas d'une exécution à
     * l'autre.
     *
     * <p>La fin par défaut est l'heure de l'horloge injectée, et non celle du système : c'est la même
     * que celle du cas d'utilisation qui date le rapport, et un test peut la fixer.
     */
    PortefeuilleRapport portefeuille(Instant debut, Instant fin, Integer jours) {
        if (debut != null && fin != null) {
            return new PortefeuilleRapport(debut, fin, null, null);
        }
        return PortefeuilleRapport.derniersJours(jours == null ? 30 : jours, horloge.instant());
    }

    /** Échappement RFC 4180 : guillemets doublés, champ encadré dès qu'il porte un séparateur. */
    private static void ecrireLigne(Writer sortie, List<String> cellules) throws IOException {
        StringBuilder ligne = new StringBuilder();
        for (int index = 0; index < cellules.size(); index++) {
            if (index > 0) {
                ligne.append(',');
            }
            String cellule = cellules.get(index) == null ? "" : cellules.get(index);
            if (cellule.indexOf(',') >= 0 || cellule.indexOf('"') >= 0 || cellule.indexOf('\n') >= 0) {
                ligne.append('"').append(cellule.replace("\"", "\"\"")).append('"');
            } else {
                ligne.append(cellule);
            }
        }
        sortie.write(ligne.append('\n').toString());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
