package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.Valeur;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.VueCorrespondance;
import ca.vinaitsolution.telesoin.application.dictionnaire.GererLeDictionnaireDesInterventions.VueFiche;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.Writer;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Dictionnaire des interventions et des services (critère 11.4 du Devis, ADR-0034) : consultation, fiche
 * d'une valeur, correspondances datées, et téléchargement en CSV pour l'harmonisation avec les nomenclatures
 * de l'établissement.
 */
@RestController
@RequestMapping("/api/dictionnaire-des-interventions")
public class DictionnaireDesInterventionsController {

    static final List<String> COLONNES_CSV = List.of("referentiel", "code", "libelle", "active", "code_externe",
            "definition", "unite", "duree_normee_minutes", "valide_du", "valide_au", "nomenclature",
            "code_correspondance", "libelle_correspondance", "correspondance_du", "correspondance_au");

    private final GererLeDictionnaireDesInterventions dictionnaire;
    private final FournisseurContexte fournisseurContexte;

    public DictionnaireDesInterventionsController(GererLeDictionnaireDesInterventions dictionnaire,
                                                  FournisseurContexte fournisseurContexte) {
        this.dictionnaire = dictionnaire;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record SaisieDeFermeture(LocalDate le) {
    }

    @GetMapping
    public List<VueFiche> consulter(HttpServletRequest requete) {
        return dictionnaire.consulter(fournisseurContexte.depuis(requete));
    }

    @PutMapping("/{type}/{valeur}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void definir(HttpServletRequest requete, @PathVariable String type, @PathVariable UUID valeur,
                        @RequestBody GererLeDictionnaireDesInterventions.SaisieDeDefinition saisie) {
        dictionnaire.definir(fournisseurContexte.depuis(requete), new Valeur(type, valeur), saisie);
    }

    @PostMapping("/{type}/{valeur}/correspondances")
    @ResponseStatus(HttpStatus.CREATED)
    public void ajouterUneCorrespondance(HttpServletRequest requete, @PathVariable String type,
                                         @PathVariable UUID valeur,
                                         @RequestBody GererLeDictionnaireDesInterventions.SaisieDeCorrespondance saisie) {
        dictionnaire.ajouterUneCorrespondance(fournisseurContexte.depuis(requete), new Valeur(type, valeur), saisie);
    }

    @PostMapping("/{type}/{valeur}/correspondances/{correspondance}/fermeture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void fermerUneCorrespondance(HttpServletRequest requete, @PathVariable String type,
                                        @PathVariable UUID valeur, @PathVariable String correspondance,
                                        @RequestBody(required = false) SaisieDeFermeture saisie) {
        dictionnaire.fermerUneCorrespondance(fournisseurContexte.depuis(requete), new Valeur(type, valeur),
                correspondance, saisie == null ? null : saisie.le());
    }

    @PostMapping("/{type}/{valeur}/correspondances/{correspondance}/retrait")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retirerUneCorrespondance(HttpServletRequest requete, @PathVariable String type,
                                         @PathVariable UUID valeur, @PathVariable String correspondance) {
        dictionnaire.retirerUneCorrespondance(fournisseurContexte.depuis(requete), new Valeur(type, valeur),
                correspondance);
    }

    /**
     * Une ligne par correspondance, ou une seule ligne pour une valeur qui n'en a pas. Une correspondance retirée
     * n'a valu aucun jour : elle ne s'exporte pas.
     */
    @GetMapping(value = "/csv", produces = "text/csv;charset=UTF-8")
    public void csv(HttpServletRequest requete, HttpServletResponse reponse) throws IOException {
        List<VueFiche> fiches = dictionnaire.consulter(fournisseurContexte.depuis(requete));
        reponse.setContentType("text/csv;charset=UTF-8");
        reponse.setCharacterEncoding("UTF-8");
        reponse.setHeader("Content-Disposition", "attachment; filename=\"dictionnaire-des-interventions.csv\"");
        Writer sortie = reponse.getWriter();
        sortie.write(CsvSimple.ligne(COLONNES_CSV));
        for (VueFiche fiche : fiches) {
            for (List<String> ligne : lignes(fiche)) {
                sortie.write(CsvSimple.ligne(ligne));
            }
        }
        sortie.flush();
    }

    static List<List<String>> lignes(VueFiche fiche) {
        List<String> communes = List.of(fiche.type(), fiche.code(), fiche.libelle(), String.valueOf(fiche.active()),
                texte(fiche.codeExterne()), texte(fiche.definition()),
                fiche.unite() == null ? "" : fiche.unite().libelle(), texte(fiche.dureeNormeeMinutes()),
                texte(fiche.valideDu()), texte(fiche.valideAu()));
        List<VueCorrespondance> valables = fiche.correspondances().stream().filter(c -> !c.retiree()).toList();
        if (valables.isEmpty()) {
            return List.of(avec(communes, List.of("", "", "", "", "")));
        }
        List<List<String>> lignes = new ArrayList<>();
        for (VueCorrespondance correspondance : valables) {
            lignes.add(avec(communes, List.of(correspondance.nomenclature().libelle(), correspondance.code(),
                    texte(correspondance.libelle()), texte(correspondance.valideDu()),
                    texte(correspondance.valideAu()))));
        }
        return lignes;
    }

    private static List<String> avec(List<String> debut, List<String> fin) {
        List<String> ligne = new ArrayList<>(debut);
        ligne.addAll(fin);
        return ligne;
    }

    private static String texte(Object valeur) {
        return Objects.toString(valeur, "");
    }
}
