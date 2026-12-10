package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.referentiel.EchangerLesReferentiels;
import ca.vinaitsolution.telesoin.domain.referentiel.ReferentielInvalide;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Format CSV de l'échange des référentiels (DYN-03) : le fichier est fait pour être ouvert dans un
 * tableur, corrigé, puis réimporté.
 *
 * <p>À l'écriture, une cellule qui commence par « = », « + », « - » ou « @ » reçoit une apostrophe
 * en tête, comme l'export du journal : un tableur l'exécuterait sinon comme une formule. À la
 * lecture, cette apostrophe est retirée, de sorte qu'un aller-retour rend la valeur intacte.
 *
 * <p>Le séparateur se déduit de la ligne d'en-tête : un tableur réglé en français enregistre avec
 * des points-virgules, et refuser son fichier ferait échouer le cas le plus courant.
 */
final class CsvDesReferentiels {

    private static final String DECLENCHEURS = "=+-@";

    private CsvDesReferentiels() {
    }

    static String ecrire(EchangerLesReferentiels.Tableau tableau) {
        StringBuilder csv = new StringBuilder();
        ligne(csv, tableau.entetes());
        tableau.lignes().forEach(ligne -> ligne(csv, ligne));
        return csv.toString();
    }

    private static void ligne(StringBuilder csv, List<String> cellules) {
        for (int rang = 0; rang < cellules.size(); rang++) {
            if (rang > 0) {
                csv.append(',');
            }
            csv.append(cellule(cellules.get(rang)));
        }
        csv.append("\r\n");
    }

    static String cellule(String valeur) {
        String neutralisee = !valeur.isEmpty() && DECLENCHEURS.indexOf(valeur.charAt(0)) >= 0 ? "'" + valeur : valeur;
        boolean aEncadrer = neutralisee.indexOf(',') >= 0 || neutralisee.indexOf(';') >= 0
                || neutralisee.indexOf('"') >= 0 || neutralisee.indexOf('\n') >= 0 || neutralisee.indexOf('\r') >= 0;
        return aEncadrer ? '"' + neutralisee.replace("\"", "\"\"") + '"' : neutralisee;
    }

    /** Lit le fichier en lignes nommées par l'en-tête; la ligne 1 est l'en-tête. */
    static List<EchangerLesReferentiels.LigneLue> lire(String contenu) {
        String texte = contenu.startsWith("﻿") ? contenu.substring(1) : contenu;
        char separateur = separateur(texte);
        List<List<String>> enregistrements = enregistrements(texte, separateur);
        if (enregistrements.isEmpty()) {
            throw new ReferentielInvalide("refus.infrastructure.web.fichier-vide-ligne-tete-attendue",
                    "Le fichier est vide : la ligne d'en-tête est attendue.");
        }
        List<String> entetes = enregistrements.getFirst().stream().map(e -> e.strip().toLowerCase(java.util.Locale.ROOT)).toList();
        List<EchangerLesReferentiels.LigneLue> lignes = new ArrayList<>();
        for (int rang = 1; rang < enregistrements.size(); rang++) {
            List<String> cellules = enregistrements.get(rang);
            if (cellules.stream().allMatch(String::isBlank)) {
                continue;
            }
            Map<String, String> champs = new LinkedHashMap<>();
            for (int colonne = 0; colonne < entetes.size(); colonne++) {
                champs.put(entetes.get(colonne), colonne < cellules.size() ? restaurer(cellules.get(colonne)) : "");
            }
            lignes.add(new EchangerLesReferentiels.LigneLue(rang + 1, champs));
        }
        return lignes;
    }

    private static String restaurer(String cellule) {
        return cellule.length() > 1 && cellule.charAt(0) == '\'' && DECLENCHEURS.indexOf(cellule.charAt(1)) >= 0
                ? cellule.substring(1) : cellule;
    }

    private static char separateur(String texte) {
        int finEntete = texte.indexOf('\n');
        String entete = finEntete < 0 ? texte : texte.substring(0, finEntete);
        return entete.chars().filter(c -> c == ';').count() > entete.chars().filter(c -> c == ',').count() ? ';' : ',';
    }

    /** RFC 4180 : guillemets doublés, sauts de ligne permis dans une cellule encadrée. */
    private static List<List<String>> enregistrements(String texte, char separateur) {
        List<List<String>> enregistrements = new ArrayList<>();
        List<String> courant = new ArrayList<>();
        StringBuilder cellule = new StringBuilder();
        boolean entreGuillemets = false;
        for (int i = 0; i < texte.length(); i++) {
            char c = texte.charAt(i);
            if (entreGuillemets) {
                if (c == '"' && i + 1 < texte.length() && texte.charAt(i + 1) == '"') {
                    cellule.append('"');
                    i++;
                } else if (c == '"') {
                    entreGuillemets = false;
                } else {
                    cellule.append(c);
                }
            } else if (c == '"') {
                entreGuillemets = true;
            } else if (c == separateur) {
                courant.add(cellule.toString());
                cellule.setLength(0);
            } else if (c == '\n') {
                courant.add(cellule.toString());
                cellule.setLength(0);
                enregistrements.add(courant);
                courant = new ArrayList<>();
            } else if (c != '\r') {
                cellule.append(c);
            }
        }
        if (entreGuillemets) {
            throw new ReferentielInvalide("refus.infrastructure.web.guillemet-non-referme-fichier-tronque-mal-forme",
                    "Guillemet non refermé : le fichier est tronqué ou mal formé.");
        }
        if (cellule.length() > 0 || !courant.isEmpty()) {
            courant.add(cellule.toString());
            enregistrements.add(courant);
        }
        return enregistrements;
    }
}
