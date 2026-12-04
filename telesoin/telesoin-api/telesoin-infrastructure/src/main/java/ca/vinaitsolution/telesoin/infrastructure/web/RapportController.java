package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.rapport.ForerUnIndicateur;
import ca.vinaitsolution.telesoin.application.rapport.ProduireUnRapport;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PortefeuilleRapport;
import ca.vinaitsolution.telesoin.domain.rapport.Rapport;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.io.Writer;
import java.time.Clock;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 *
 * <p>Critère 11.2 du Devis (ADR-0034) : le rapport se filtre ({@code filtre=colonne:OPERATEUR:valeur},
 * répétable) et se trie ({@code tri=colonne}, {@code sens=CROISSANT|DECROISSANT}) sur ses colonnes
 * déclarées, et une ligne s'ouvre sur son détail ({@code …/detail?ligne.<colonne>=valeur}). Ces paramètres
 * sont lus et vérifiés par le domaine contre la liste des colonnes du rapport; aucun n'atteint la requête.
 */
@RestController
@RequestMapping("/api/rapports")
public class RapportController {

    private static final String PREFIXE_DE_LIGNE = "ligne.";

    private final ProduireUnRapport produireUnRapport;
    private final ForerUnIndicateur forerUnIndicateur;
    private final FournisseurContexte fournisseurContexte;
    private final Clock horloge;

    public RapportController(ProduireUnRapport produireUnRapport, ForerUnIndicateur forerUnIndicateur,
                             FournisseurContexte fournisseurContexte, Clock horloge) {
        this.produireUnRapport = produireUnRapport;
        this.forerUnIndicateur = forerUnIndicateur;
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

    /**
     * Période, territoire, filtres et tri d'une demande de rapport, tels que l'adresse les porte.
     *
     * <p>Lue paramètre par paramètre, nommément, et non liée par le {@code DataBinder} de Spring MVC : la liaison
     * implicite accepte des chemins de propriétés fournis par l'appelant (CVE-2026-59282, déni de service, corrigée
     * seulement dans une révision commerciale de Spring Framework 6.2; registre C-2026-007). Une valeur mal écrite
     * est refusée en 400, comme la liaison le faisait.
     */
    public record Demande(Instant debut, Instant fin, Integer jours, String territoire, List<String> filtre,
                          String tri, String sens) {

        static Demande depuis(HttpServletRequest requete) {
            String[] filtres = requete.getParameterValues("filtre");
            return new Demande(instant(requete, "debut"), instant(requete, "fin"), entier(requete, "jours"),
                    requete.getParameter("territoire"), filtres == null ? null : List.of(filtres),
                    requete.getParameter("tri"), requete.getParameter("sens"));
        }

        private static Instant instant(HttpServletRequest requete, String nom) {
            String saisi = requete.getParameter(nom);
            if (saisi == null || saisi.isBlank()) {
                return null;
            }
            try {
                return Instant.parse(saisi);
            } catch (DateTimeParseException illisible) {
                throw new IllegalArgumentException("Paramètre « " + nom + " » : instant ISO-8601 attendu.", illisible);
            }
        }

        private static Integer entier(HttpServletRequest requete, String nom) {
            String saisi = requete.getParameter(nom);
            if (saisi == null || saisi.isBlank()) {
                return null;
            }
            try {
                return Integer.valueOf(saisi.trim());
            } catch (NumberFormatException illisible) {
                throw new IllegalArgumentException("Paramètre « " + nom + " » : nombre entier attendu.", illisible);
            }
        }
    }

    @GetMapping("/{code}")
    @ParametresDUneDemandeDeRapport
    public VueRapport produire(HttpServletRequest requete, @PathVariable String code) {
        Demande demande = Demande.depuis(requete);
        TypeRapport type = typeDepuis(code);
        Rapport rapport = produireUnRapport.executer(contexte(requete), type, portefeuille(demande),
                affichage(demande));

        return new VueRapport(type.code(), type.titre(), type.description(),
                type.colonnes().stream().map(TypeRapport.ColonneRapport::nom).toList(),
                type.colonnes().stream().map(TypeRapport.ColonneRapport::description).toList(),
                rapport.lignes(), rapport.portefeuille().debut(), rapport.portefeuille().fin(),
                rapport.produitA(), rapport.estVide());
    }

    /**
     * Le détail nominatif d'une ligne (critère 11.2) : la ligne se désigne par ses colonnes de dimension,
     * chacune passée en {@code ligne.<colonne>}. Le cas d'utilisation vérifie qu'elles sont exactement celles
     * que le rapport déclare.
     */
    @GetMapping("/{code}/detail")
    @ParametresDUneDemandeDeRapport
    public ForerUnIndicateur.VueDuDetail detail(HttpServletRequest requete, @PathVariable String code,
                                                @RequestParam Map<String, String> parametres) {
        Map<String, String> ligne = new LinkedHashMap<>();
        parametres.forEach((nom, valeur) -> {
            if (nom.startsWith(PREFIXE_DE_LIGNE)) {
                ligne.put(nom.substring(PREFIXE_DE_LIGNE.length()), valeur);
            }
        });
        return forerUnIndicateur.detail(contexte(requete), typeDepuis(code), portefeuille(Demande.depuis(requete)),
                ligne);
    }

    @GetMapping(value = "/{code}/csv", produces = "text/csv;charset=UTF-8")
    @ParametresDUneDemandeDeRapport
    public void csv(HttpServletRequest requete, HttpServletResponse reponse,
                    @PathVariable String code) throws IOException {
        Demande demande = Demande.depuis(requete);
        TypeRapport type = typeDepuis(code);
        Rapport rapport = produireUnRapport.executer(contexte(requete), type, portefeuille(demande),
                affichage(demande));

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
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.rapport-inconnu-consultez-api-rapports-catalogue",
                        "Rapport inconnu : « {{code}} ». Consultez /api/rapports pour le catalogue.",
                        ParametreDeRefus.texte("code", String.valueOf(code))));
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
        return portefeuille(new Demande(debut, fin, jours, null, null, null, null));
    }

    PortefeuilleRapport portefeuille(Demande demande) {
        if (demande.debut() != null && demande.fin() != null) {
            return new PortefeuilleRapport(demande.debut(), demande.fin(), demande.territoire(), null);
        }
        PortefeuilleRapport glissant = PortefeuilleRapport.derniersJours(
                demande.jours() == null ? 30 : demande.jours(), horloge.instant());
        return new PortefeuilleRapport(glissant.debut(), glissant.fin(), demande.territoire(), null);
    }

    /**
     * Les filtres arrivent en {@code colonne:OPERATEUR:valeur}; la valeur peut contenir des deux-points.
     * Une comparaison inconnue est refusée en clair, sans valeur par défaut qui changerait le sens du filtre.
     */
    static AffichageDuRapport affichage(Demande demande) {
        List<FiltreDeColonne> filtres = Optional.ofNullable(demande.filtre()).orElse(List.of()).stream()
                .map(RapportController::filtre).toList();
        Optional<TriDeColonne> tri = Optional.ofNullable(demande.tri()).filter(colonne -> !colonne.isBlank())
                .map(colonne -> new TriDeColonne(colonne, sens(demande.sens())));
        return new AffichageDuRapport(filtres, tri);
    }

    private static FiltreDeColonne filtre(String saisi) {
        String[] parties = saisi.split(":", 3);
        if (parties.length < 3) {
            throw new RegleMetierViolee("refus.infrastructure.web.filtre-ecrit-colonne-operateur-valeur-non",
                    "Un filtre s'écrit colonne:OPERATEUR:valeur, non « {{saisi}} ».",
                    ParametreDeRefus.texte("saisi", String.valueOf(saisi)));
        }
        OperateurDeFiltre operateur = Arrays.stream(OperateurDeFiltre.values())
                .filter(candidat -> candidat.name().equals(parties[1])).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.comparaison-inconnue-attendue",
                        "Comparaison inconnue : « {{parties}} »; attendue : {{operateurDeFiltre}}.",
                        ParametreDeRefus.texte("parties", String.valueOf(parties[1])),
                        ParametreDeRefus.texte("operateurDeFiltre", String.valueOf(Arrays.toString(OperateurDeFiltre.values())))));
        return new FiltreDeColonne(parties[0], operateur, parties[2]);
    }

    private static SensDuTri sens(String saisi) {
        if (saisi == null || saisi.isBlank()) {
            return SensDuTri.CROISSANT;
        }
        return Arrays.stream(SensDuTri.values()).filter(candidat -> candidat.name().equals(saisi)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.sens-tri-inconnu",
                        "Sens de tri inconnu : « {{saisi}} ».",
                        ParametreDeRefus.texte("saisi", String.valueOf(saisi))));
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
