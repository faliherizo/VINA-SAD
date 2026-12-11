package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.analytique.ComposerDesGraphiquesAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.ForerUneTuile;
import ca.vinaitsolution.telesoin.application.analytique.GererLesTableauxDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.AgregatDeMesure;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.DonneesDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.GranulariteDeRegroupement;
import ca.vinaitsolution.telesoin.domain.analytique.MesureDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.PointAForer;
import ca.vinaitsolution.telesoin.domain.analytique.PointDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.RegroupementDeGraphique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.TableauDeBord;
import ca.vinaitsolution.telesoin.domain.analytique.TuileDeTableau;
import ca.vinaitsolution.telesoin.domain.analytique.TypeDeGraphique;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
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
 * Les tableaux de bord graphiques sur les vues analytiques (critère 11.3 du Devis, ADR-0139) : composer ou
 * rafraîchir un graphique, enregistrer, partager et supprimer un tableau; ouvrir le détail d'un point (critère 11.2,
 * US-618). Les décisions sont prises par les cas d'utilisation; cette classe ne fait que traduire.
 */
@RestController
@RequestMapping("/api/rapports/analytique")
public class TableauxDeBordController {

    private final ComposerDesGraphiquesAnalytiques graphiques;
    private final ForerUneTuile forer;
    private final GererLesTableauxDeBord tableaux;
    private final FournisseurContexte fournisseurContexte;

    public TableauxDeBordController(ComposerDesGraphiquesAnalytiques graphiques, ForerUneTuile forer,
                                    GererLesTableauxDeBord tableaux, FournisseurContexte fournisseurContexte) {
        this.graphiques = graphiques;
        this.forer = forer;
        this.tableaux = tableaux;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record SaisieDeMesure(@NotBlank String agregat, String colonne) {
    }

    public record SaisieDeRegroupement(@NotBlank String colonne, String granularite) {
    }

    /** Ce qu'un écran envoie pour composer un graphique; le regroupement est absent pour un indicateur. */
    public record SaisieDeGraphique(@NotBlank String vue, @NotBlank String type, @NotNull @Valid SaisieDeMesure mesure,
                                    @Valid SaisieDeRegroupement regroupement,
                                    List<ConstructeurDeRapportsController.@Valid SaisieDeFiltre> filtres) {
    }

    public record SaisieDeTuile(@NotBlank String titre, @NotNull @Valid SaisieDeGraphique graphique) {
    }

    public record SaisieDeTableau(@NotBlank String nom, @NotEmpty List<@NotNull @Valid SaisieDeTuile> tuiles,
                                  String partage) {
    }

    /**
     * Un point : l'étiquette de son groupe en texte ({@code vide} quand la colonne n'a pas de valeur), la valeur
     * mesurée (absente si l'agrégat ne porte sur aucune valeur), et {@code autres} pour la part qui réunit les petits
     * groupes d'un anneau.
     */
    public record Point(String etiquette, boolean vide, BigDecimal valeur, boolean autres) {
    }

    public record Graphique(String type, List<Point> points, boolean tronque) {
    }

    /** Le point d'une tuile dont on ouvre le détail : la tuile telle qu'elle est composée, puis le point rendu. */
    public record SaisieDuDetail(@NotNull @Valid SaisieDeGraphique graphique, String etiquette, boolean vide,
                                 boolean autres) {
    }

    /** Les lignes pseudonymisées de la vue qui composent le point; {@code suite} si d'autres ne sont pas montrées. */
    public record DetailDUnPoint(List<String> entetes, List<List<String>> lignes, boolean suite) {
    }

    public record TableauEnregistre(String identifiant, String nom, List<SaisieDeTuile> tuiles, String partage,
                                    boolean mien, Instant modifieA) {
    }

    @PostMapping("/graphique")
    public Graphique graphique(HttpServletRequest requete, @Valid @RequestBody SaisieDeGraphique saisie) {
        return graphique(graphiques.composer(fournisseurContexte.depuis(requete), definition(saisie)));
    }

    @PostMapping("/graphique/detail")
    public DetailDUnPoint detail(HttpServletRequest requete, @Valid @RequestBody SaisieDuDetail saisie) {
        ResultatAnalytique lu = forer.detail(fournisseurContexte.depuis(requete), definition(saisie.graphique()),
                new PointAForer(saisie.etiquette(), saisie.vide(), saisie.autres()));
        return new DetailDUnPoint(lu.entetes(), ConstructeurDeRapportsController.textes(lu), lu.suite());
    }

    @GetMapping("/tableaux-de-bord")
    public List<TableauEnregistre> lister(HttpServletRequest requete) {
        var contexte = fournisseurContexte.depuis(requete);
        return tableaux.lister(contexte).stream().map(tableau -> vue(tableau, contexte.identifiantUtilisateur()))
                .toList();
    }

    @PostMapping("/tableaux-de-bord")
    @ResponseStatus(HttpStatus.CREATED)
    public TableauEnregistre enregistrer(HttpServletRequest requete, @Valid @RequestBody SaisieDeTableau saisie) {
        var contexte = fournisseurContexte.depuis(requete);
        return vue(tableaux.enregistrer(contexte, contenu(saisie)), contexte.identifiantUtilisateur());
    }

    @PutMapping("/tableaux-de-bord/{identifiant}")
    public TableauEnregistre modifier(HttpServletRequest requete, @PathVariable String identifiant,
                                      @Valid @RequestBody SaisieDeTableau saisie) {
        var contexte = fournisseurContexte.depuis(requete);
        return vue(tableaux.modifier(contexte, identifiant, contenu(saisie)), contexte.identifiantUtilisateur());
    }

    @DeleteMapping("/tableaux-de-bord/{identifiant}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(HttpServletRequest requete, @PathVariable String identifiant) {
        tableaux.supprimer(fournisseurContexte.depuis(requete), identifiant);
    }

    static Graphique graphique(DonneesDeGraphique donnees) {
        return new Graphique(donnees.type().name(), donnees.points().stream().map(TableauxDeBordController::point)
                .toList(), donnees.tronque());
    }

    private static Point point(PointDeGraphique point) {
        return new Point(point.etiquette().enTexte(), point.etiquette() instanceof Cellule.Vide,
                point.nombre().orElse(null), point.autres());
    }

    static DefinitionDeGraphique definition(SaisieDeGraphique saisie) {
        RegroupementDeGraphique regroupement = Optional.ofNullable(saisie.regroupement())
                .map(choisi -> new RegroupementDeGraphique(choisi.colonne(), choisi.granularite() == null ? null
                        : choix(GranulariteDeRegroupement.class, choisi.granularite()))).orElse(null);
        List<DefinitionDeRapport.Filtre> filtres = Optional.ofNullable(saisie.filtres()).orElse(List.of()).stream()
                .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(),
                        choix(OperateurDeFiltre.class, filtre.operateur()), filtre.valeur())).toList();
        return new DefinitionDeGraphique(saisie.vue(), choix(TypeDeGraphique.class, saisie.type()),
                new MesureDeGraphique(choix(AgregatDeMesure.class, saisie.mesure().agregat()),
                        saisie.mesure().colonne()), regroupement, filtres);
    }

    static TableauDeBord.Contenu contenu(SaisieDeTableau saisie) {
        PorteeDuPartage partage = saisie.partage() == null ? PorteeDuPartage.PERSONNELLE
                : choix(PorteeDuPartage.class, saisie.partage());
        return new TableauDeBord.Contenu(saisie.nom(), saisie.tuiles().stream()
                .map(tuile -> new TuileDeTableau(tuile.titre(), definition(tuile.graphique()))).toList(), partage);
    }

    /* Un choix d'une liste codée, par son nom exact; toute autre saisie est refusée en la citant. */
    private static <E extends Enum<E>> E choix(Class<E> liste, String saisi) {
        return Arrays.stream(liste.getEnumConstants()).filter(valeur -> valeur.name().equals(saisi)).findFirst()
                .orElseThrow(() -> new RegleMetierViolee("refus.web.analytique.choix-inconnu",
                        "Choix inconnu : « {{choix}} ».", ParametreDeRefus.texte("choix", saisi)));
    }

    private static TableauEnregistre vue(TableauDeBord tableau, String utilisateur) {
        return new TableauEnregistre(tableau.identifiant().toString(), tableau.nom(), tableau.tuiles().stream()
                .map(tuile -> new SaisieDeTuile(tuile.titre(), saisie(tuile.graphique()))).toList(),
                tableau.partage().name(), tableau.appartientA(utilisateur), tableau.modifieA());
    }

    private static SaisieDeGraphique saisie(DefinitionDeGraphique graphique) {
        return new SaisieDeGraphique(graphique.vue(), graphique.type().name(),
                new SaisieDeMesure(graphique.mesure().agregat().name(), graphique.mesure().colonne()),
                graphique.regroupementChoisi().map(regroupement -> new SaisieDeRegroupement(regroupement.colonne(),
                        regroupement.granularite().name())).orElse(null),
                graphique.filtres().stream().map(filtre -> new ConstructeurDeRapportsController.SaisieDeFiltre(
                        filtre.colonne(), filtre.operateur().name(), filtre.valeur())).toList());
    }
}
