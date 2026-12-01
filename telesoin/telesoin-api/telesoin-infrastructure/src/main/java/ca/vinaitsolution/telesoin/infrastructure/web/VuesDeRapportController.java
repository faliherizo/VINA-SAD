package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.rapport.ConsulterLeDictionnaireDeDonnees;
import ca.vinaitsolution.telesoin.application.rapport.GererLesVuesEnregistrees;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.AffichageDuRapport;
import ca.vinaitsolution.telesoin.domain.rapport.DictionnaireDeDonnees;
import ca.vinaitsolution.telesoin.domain.rapport.FiltreDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.domain.rapport.SensDuTri;
import ca.vinaitsolution.telesoin.domain.rapport.TriDeColonne;
import ca.vinaitsolution.telesoin.domain.rapport.TypeRapport;
import ca.vinaitsolution.telesoin.domain.rapport.VueEnregistree;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Writer;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Vues de rapport enregistrées et dictionnaire de données (critères 11.2 et 11.3 du Devis, ADR-0034).
 *
 * <p>Les deux vivent sous {@code /api/rapports}, à côté du catalogue qu'ils servent : une vue rejoue un
 * rapport, le dictionnaire décrit les données qu'un rapport ou un outil de l'établissement lit. Les
 * décisions sont prises par les cas d'utilisation; cette classe ne fait que traduire.
 */
@RestController
@RequestMapping("/api/rapports")
public class VuesDeRapportController {

    private final GererLesVuesEnregistrees vues;
    private final ConsulterLeDictionnaireDeDonnees dictionnaire;
    private final FournisseurContexte fournisseurContexte;

    public VuesDeRapportController(GererLesVuesEnregistrees vues, ConsulterLeDictionnaireDeDonnees dictionnaire,
                                   FournisseurContexte fournisseurContexte) {
        this.vues = vues;
        this.dictionnaire = dictionnaire;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record SaisieDeFiltre(String colonne, String operateur, String valeur) {
    }

    /** Ce qu'un écran envoie pour enregistrer une vue. */
    public record SaisieDeVue(String nom, String codeRapport, Integer periodeJours, String codeTerritoire,
                              List<SaisieDeFiltre> filtres, String triColonne, String triSens, String partage,
                              UUID equipe) {
    }

    @GetMapping("/vues")
    public List<GererLesVuesEnregistrees.VueDeVue> lister(HttpServletRequest requete) {
        return vues.lister(fournisseurContexte.depuis(requete));
    }

    @PostMapping("/vues")
    @ResponseStatus(HttpStatus.CREATED)
    public GererLesVuesEnregistrees.VueDeVue enregistrer(HttpServletRequest requete, @RequestBody SaisieDeVue saisie) {
        return vues.enregistrer(fournisseurContexte.depuis(requete), parametres(saisie), partage(saisie));
    }

    @PutMapping("/vues/{identifiant}")
    public GererLesVuesEnregistrees.VueDeVue modifier(HttpServletRequest requete, @PathVariable String identifiant,
                                                      @RequestBody SaisieDeVue saisie) {
        return vues.modifier(fournisseurContexte.depuis(requete), identifiant, parametres(saisie), partage(saisie));
    }

    @DeleteMapping("/vues/{identifiant}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(HttpServletRequest requete, @PathVariable String identifiant) {
        vues.supprimer(fournisseurContexte.depuis(requete), identifiant);
    }

    @GetMapping("/dictionnaire-de-donnees")
    public DictionnaireDeDonnees.Contenu dictionnaire(HttpServletRequest requete) {
        return dictionnaire.lire(fournisseurContexte.depuis(requete));
    }

    /** Une ligne par colonne : le même format que le dictionnaire.csv de l'export complet. */
    @GetMapping(value = "/dictionnaire-de-donnees/csv", produces = "text/csv;charset=UTF-8")
    public void dictionnaireCsv(HttpServletRequest requete, HttpServletResponse reponse) throws IOException {
        DictionnaireDeDonnees.Contenu contenu = dictionnaire.lire(fournisseurContexte.depuis(requete));
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition", "attachment; filename=\"dictionnaire-de-donnees.csv\"");
        Writer sortie = reponse.getWriter();
        sortie.write(CsvSimple.ligne(List.of("table", "fichier", "portee", "signification_table", "colonne", "type",
                "obligatoire", "signification_colonne")));
        for (DictionnaireDeDonnees.Table table : contenu.tables()) {
            for (DictionnaireDeDonnees.Colonne colonne : table.colonnes()) {
                sortie.write(CsvSimple.ligne(List.of(table.nom(), table.fichier(), table.portee(), table.signification(),
                        colonne.nom(), colonne.type(), String.valueOf(colonne.obligatoire()), colonne.signification())));
            }
        }
        sortie.flush();
    }

    static VueEnregistree.Parametres parametres(SaisieDeVue saisie) {
        TypeRapport type = Arrays.stream(TypeRapport.values())
                .filter(candidat -> candidat.code().equals(saisie.codeRapport())).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.rapport-inconnu",
                        "Rapport inconnu : « {{saisie}} ».",
                        ParametreDeRefus.texte("saisie", String.valueOf(saisie.codeRapport()))));
        List<FiltreDeColonne> filtres = Optional.ofNullable(saisie.filtres()).orElse(List.of()).stream()
                .map(filtre -> new FiltreDeColonne(filtre.colonne(), valeur(OperateurDeFiltre.class,
                        filtre.operateur(), "Comparaison"), filtre.valeur()))
                .toList();
        Optional<TriDeColonne> tri = Optional.ofNullable(saisie.triColonne()).filter(colonne -> !colonne.isBlank())
                .map(colonne -> new TriDeColonne(colonne, saisie.triSens() == null ? SensDuTri.CROISSANT
                        : valeur(SensDuTri.class, saisie.triSens(), "Sens de tri")));
        return new VueEnregistree.Parametres(saisie.nom(), type,
                saisie.periodeJours() == null ? 30 : saisie.periodeJours(), saisie.codeTerritoire(),
                new AffichageDuRapport(filtres, tri));
    }

    static VueEnregistree.Partage partage(SaisieDeVue saisie) {
        PorteeDuPartage portee = saisie.partage() == null ? PorteeDuPartage.PERSONNELLE
                : valeur(PorteeDuPartage.class, saisie.partage(), "Partage");
        return new VueEnregistree.Partage(portee,
                portee == PorteeDuPartage.EQUIPE && saisie.equipe() != null ? new IdentifiantEquipe(saisie.equipe())
                        : null);
    }

    private static <E extends Enum<E>> E valeur(Class<E> type, String saisi, String quoi) {
        return Arrays.stream(type.getEnumConstants()).filter(candidat -> candidat.name().equals(saisi)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.inconnu",
                        "{{quoi}} inconnu : « {{saisi}} ».",
                        ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                        ParametreDeRefus.texte("saisi", String.valueOf(saisi))));
    }
}
