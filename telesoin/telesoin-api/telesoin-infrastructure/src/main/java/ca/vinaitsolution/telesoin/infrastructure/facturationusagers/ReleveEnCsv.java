package ca.vinaitsolution.telesoin.infrastructure.facturationusagers;

import ca.vinaitsolution.telesoin.application.facturationusagers.DocumentExporte;
import ca.vinaitsolution.telesoin.application.facturationusagers.FormatDExport;
import ca.vinaitsolution.telesoin.application.facturationusagers.RedactionDuReleve;
import ca.vinaitsolution.telesoin.application.facturationusagers.ReleveARediger;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDAvoir;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDeLigne;
import ca.vinaitsolution.telesoin.application.facturationusagers.VuesDeLaFacturationDesUsagers.VueDuType;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Le relevé en CSV (US-630, ADR-0250) : UTF-8 avec marque d'ordre, pour Excel, comme les rapports du constructeur.
 * Deux colonnes, rubrique et valeur; le détail, s'il est destiné à l'établissement, suit sous son propre en-tête.
 */
public final class ReleveEnCsv implements RedactionDuReleve {

    static final String TYPE_DE_CONTENU = "text/csv;charset=UTF-8";
    private static final String FIN_DE_LIGNE = "\r\n";

    private final TraductionDesLibelles traduction;

    public ReleveEnCsv(TraductionDesLibelles traduction) {
        this.traduction = traduction;
    }

    @Override
    public FormatDExport format() {
        return FormatDExport.CSV;
    }

    @Override
    public DocumentExporte rediger(ReleveARediger releve) {
        RubriquesDuReleve rubriques = new RubriquesDuReleve(traduction, releve.langue());
        StringBuilder csv = new StringBuilder("﻿");
        ligne(csv, rubriques.libelle("rubrique"), rubriques.libelle("valeur"));
        rubriques.entete(releve.releve()).forEach(rubrique -> ligne(csv, rubrique.libelle(), rubrique.valeur()));
        rubriques.effectifs(releve.releve().totaux().effectifs())
                .forEach(rubrique -> ligne(csv, rubrique.libelle(), rubrique.valeur()));
        type(csv, rubriques, releve.releve().totaux().courtTerme());
        type(csv, rubriques, releve.releve().totaux().longTerme());
        rubriques.montants(releve.releve()).forEach(rubrique -> ligne(csv, rubrique.libelle(), rubrique.valeur()));
        for (VueDAvoir avoir : releve.releve().avoirs()) {
            RubriquesDuReleve.Rubrique rubrique = rubriques.avoir(avoir);
            ligne(csv, rubrique.libelle(), rubrique.valeur());
        }
        rubriques.cloture(releve.releve()).forEach(rubrique -> ligne(csv, rubrique.libelle(), rubrique.valeur()));
        ligne(csv, rubriques.libelle("mention"), rubriques.mention(releve));
        detail(csv, rubriques, releve.lignes());
        return new DocumentExporte(csv.toString().getBytes(StandardCharsets.UTF_8), TYPE_DE_CONTENU,
                releve.nomDeBase() + ".csv");
    }

    private static void type(StringBuilder csv, RubriquesDuReleve rubriques, VueDuType type) {
        String prefixe = rubriques.libelle("type." + type.type()) + " — ";
        rubriques.type(type).forEach(rubrique -> ligne(csv, prefixe + rubrique.libelle(), rubrique.valeur()));
    }

    private static void detail(StringBuilder csv, RubriquesDuReleve rubriques, List<VueDeLigne> lignes) {
        if (lignes.isEmpty()) {
            return;
        }
        csv.append(FIN_DE_LIGNE);
        ligne(csv, rubriques.libelle("pseudonyme"), rubriques.libelle("type"), rubriques.libelle("bascule"));
        for (VueDeLigne ligne : lignes) {
            ligne(csv, ligne.pseudonyme(), rubriques.libelle("type." + ligne.type()),
                    rubriques.libelle(ligne.basculeEnLongTerme() ? "oui" : "non"));
        }
    }

    private static void ligne(StringBuilder csv, String... champs) {
        for (int i = 0; i < champs.length; i++) {
            csv.append(i == 0 ? "" : ",").append(champ(champs[i]));
        }
        csv.append(FIN_DE_LIGNE);
    }

    /* RFC 4180, et une formule n'est jamais interprétée par le tableur (injection CSV) : un motif d'avoir est saisi. */
    static String champ(String valeur) {
        String sur = !valeur.isEmpty() && "=+-@\t\r".indexOf(valeur.charAt(0)) >= 0 ? "'" + valeur : valeur;
        return "\"" + sur.replace("\"", "\"\"") + "\"";
    }
}
