package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.analytique.ConstruireDesRapportsAnalytiques;
import ca.vinaitsolution.telesoin.application.analytique.GererLesRapportsAnalytiques;
import ca.vinaitsolution.telesoin.domain.analytique.CatalogueAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.Cellule;
import ca.vinaitsolution.telesoin.domain.analytique.DefinitionDeRapport;
import ca.vinaitsolution.telesoin.domain.analytique.RapportAnalytique;
import ca.vinaitsolution.telesoin.domain.analytique.ResultatAnalytique;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.rapport.OperateurDeFiltre;
import ca.vinaitsolution.telesoin.domain.rapport.PorteeDuPartage;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.io.Writer;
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
 * Le constructeur de rapports sur les vues analytiques (critère 11.3 du Devis, ADR-0098) : catalogue, aperçu, export
 * CSV, rapports enregistrés. Les décisions sont prises par les cas d'utilisation; cette classe ne fait que traduire.
 */
@RestController
@RequestMapping("/api/rapports/analytique")
public class ConstructeurDeRapportsController {

    private final ConstruireDesRapportsAnalytiques constructeur;
    private final GererLesRapportsAnalytiques rapports;
    private final FournisseurContexte fournisseurContexte;

    public ConstructeurDeRapportsController(ConstruireDesRapportsAnalytiques constructeur,
                                            GererLesRapportsAnalytiques rapports,
                                            FournisseurContexte fournisseurContexte) {
        this.constructeur = constructeur;
        this.rapports = rapports;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record SaisieDeFiltre(@NotBlank String colonne, @NotBlank String operateur, @NotBlank String valeur) {
    }

    /** Ce qu'un écran envoie pour composer un rapport. */
    public record SaisieDeDefinition(@NotBlank String vue, @NotEmpty List<@NotBlank String> colonnes,
                                     List<@Valid SaisieDeFiltre> filtres, boolean compter) {
    }

    /** Ce qu'un écran envoie pour enregistrer un rapport. */
    public record SaisieDeRapport(@NotBlank String nom, @NotNull @Valid SaisieDeDefinition definition,
                                  String partage) {
    }

    public record ColonneDuCatalogue(String nom, String nature, String description, List<String> comparaisons) {
    }

    public record VueDuCatalogue(String nom, String description, List<ColonneDuCatalogue> colonnes) {
    }

    public record Catalogue(List<VueDuCatalogue> vues) {
    }

    public record Apercu(List<String> entetes, List<List<String>> lignes, boolean suite) {
    }

    public record RapportEnregistre(String identifiant, String nom, SaisieDeDefinition definition, String partage,
                                    boolean mien, Instant modifieA) {
    }

    @GetMapping("/catalogue")
    public Catalogue catalogue(HttpServletRequest requete) {
        return catalogue(constructeur.catalogue(fournisseurContexte.depuis(requete)));
    }

    @PostMapping("/apercu")
    public Apercu apercu(HttpServletRequest requete, @Valid @RequestBody SaisieDeDefinition saisie) {
        ResultatAnalytique resultat = constructeur.apercu(fournisseurContexte.depuis(requete), definition(saisie));
        return new Apercu(resultat.entetes(), textes(resultat), resultat.suite());
    }

    /** Le même rapport en CSV (UTF-8 avec marque d'ordre, pour Excel); l'en-tête « X-Lignes-Restantes » dit s'il est tronqué. */
    @PostMapping(value = "/csv", produces = "text/csv;charset=UTF-8")
    public void csv(HttpServletRequest requete, @Valid @RequestBody SaisieDeDefinition saisie,
                    HttpServletResponse reponse) throws IOException {
        ResultatAnalytique resultat = constructeur.exporter(fournisseurContexte.depuis(requete), definition(saisie));
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition", "attachment; filename=\"rapport-" + saisie.vue() + ".csv\"");
        reponse.setHeader("X-Lignes-Restantes", Boolean.toString(resultat.suite()));
        Writer sortie = reponse.getWriter();
        sortie.write('﻿');
        sortie.write(CsvSimple.ligne(resultat.entetes()));
        for (List<String> ligne : textes(resultat)) {
            sortie.write(CsvSimple.ligne(ligne));
        }
        sortie.flush();
    }

    @GetMapping("/enregistres")
    public List<RapportEnregistre> lister(HttpServletRequest requete) {
        var contexte = fournisseurContexte.depuis(requete);
        return rapports.lister(contexte).stream().map(rapport -> vue(rapport, contexte.identifiantUtilisateur()))
                .toList();
    }

    @PostMapping("/enregistres")
    @ResponseStatus(HttpStatus.CREATED)
    public RapportEnregistre enregistrer(HttpServletRequest requete, @Valid @RequestBody SaisieDeRapport saisie) {
        var contexte = fournisseurContexte.depuis(requete);
        return vue(rapports.enregistrer(contexte, contenu(saisie)), contexte.identifiantUtilisateur());
    }

    @PutMapping("/enregistres/{identifiant}")
    public RapportEnregistre modifier(HttpServletRequest requete, @PathVariable String identifiant,
                                      @Valid @RequestBody SaisieDeRapport saisie) {
        var contexte = fournisseurContexte.depuis(requete);
        return vue(rapports.modifier(contexte, identifiant, contenu(saisie)), contexte.identifiantUtilisateur());
    }

    @DeleteMapping("/enregistres/{identifiant}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void supprimer(HttpServletRequest requete, @PathVariable String identifiant) {
        rapports.supprimer(fournisseurContexte.depuis(requete), identifiant);
    }

    static Catalogue catalogue(CatalogueAnalytique catalogue) {
        return new Catalogue(catalogue.vues().stream().map(vue -> new VueDuCatalogue(vue.nom(), vue.description(),
                vue.colonnes().stream().map(colonne -> new ColonneDuCatalogue(colonne.nom(), colonne.nature().name(),
                        colonne.description(), colonne.nature().comparaisons().stream().map(Enum::name).sorted()
                                .toList())).toList())).toList());
    }

    static DefinitionDeRapport definition(SaisieDeDefinition saisie) {
        List<DefinitionDeRapport.Filtre> filtres = Optional.ofNullable(saisie.filtres()).orElse(List.of()).stream()
                .map(filtre -> new DefinitionDeRapport.Filtre(filtre.colonne(), operateur(filtre.operateur()),
                        filtre.valeur())).toList();
        return new DefinitionDeRapport(saisie.vue(), saisie.colonnes(), filtres, saisie.compter());
    }

    static RapportAnalytique.Contenu contenu(SaisieDeRapport saisie) {
        PorteeDuPartage partage = saisie.partage() == null ? PorteeDuPartage.PERSONNELLE
                : Arrays.stream(PorteeDuPartage.values()).filter(portee -> portee.name().equals(saisie.partage()))
                        .findFirst().orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.partage-inconnu",
                                "Partage inconnu : « {{saisie}} ».",
                                ParametreDeRefus.texte("saisie", String.valueOf(saisie.partage()))));
        return new RapportAnalytique.Contenu(saisie.nom(), definition(saisie.definition()), partage);
    }

    private static OperateurDeFiltre operateur(String saisi) {
        return Arrays.stream(OperateurDeFiltre.values()).filter(operateur -> operateur.name().equals(saisi))
                .findFirst().orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.comparaison-inconnue",
                        "Comparaison inconnue : « {{saisi}} ».",
                        ParametreDeRefus.texte("saisi", String.valueOf(saisi))));
    }

    private static List<List<String>> textes(ResultatAnalytique resultat) {
        return resultat.lignes().stream().map(ligne -> ligne.stream().map(Cellule::enTexte).toList()).toList();
    }

    private static RapportEnregistre vue(RapportAnalytique rapport, String utilisateur) {
        DefinitionDeRapport definition = rapport.definition();
        SaisieDeDefinition saisie = new SaisieDeDefinition(definition.vue(), definition.colonnes(),
                definition.filtres().stream().map(filtre -> new SaisieDeFiltre(filtre.colonne(),
                        filtre.operateur().name(), filtre.valeur())).toList(), definition.compter());
        return new RapportEnregistre(rapport.identifiant().toString(), rapport.nom(), saisie, rapport.partage().name(),
                rapport.appartientA(utilisateur), rapport.modifieA());
    }
}
