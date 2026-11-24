package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.journal.ConsulterLeJournal.VueEntree;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Rédaction CSV du journal exporté (FONC-S02, Contrat 10.12.02), ligne à ligne dans la réponse.
 *
 * <p>Les en-têtes de la réponse ne sont posés qu'à la première ligne écrite : un refus d'accès ou une
 * période invalide, levés avant toute entrée, gardent ainsi leur réponse d'erreur ordinaire au lieu
 * d'un fichier vide.
 *
 * <p>Trois choix de forme, chacun motivé :
 * <ul>
 *   <li>point-virgule et marque d'ordre UTF-8 : c'est ce qu'un tableur réglé en français canadien
 *       ouvre sans assistant d'importation, accents compris;</li>
 *   <li>date avec son décalage horaire : la ligne se relit sans ambiguïté, changement d'heure
 *       compris;</li>
 *   <li>une valeur qui commence par {@code = + - @} est préfixée d'une apostrophe : un tableur
 *       l'exécuterait sinon comme une formule — un identifiant d'auteur malveillant deviendrait un
 *       lien piégé dans le poste de l'organisme.</li>
 * </ul>
 */
final class RedactionCsvDuJournal {

    static final List<String> COLONNES = List.of("survenu_a", "auteur", "roles", "acte", "libelle_acte",
            "dossier", "issue", "duree_ms", "par_la_plateforme", "precision");

    private static final char SEPARATEUR = ';';
    private static final DateTimeFormatter DATE = DateTimeFormatter.ISO_OFFSET_DATE_TIME;

    private final HttpServletResponse reponse;
    private final String nomDeFichier;
    private final ZoneId fuseau;
    private PrintWriter sortie;

    RedactionCsvDuJournal(HttpServletResponse reponse, String nomDeFichier, ZoneId fuseau) {
        this.reponse = reponse;
        this.nomDeFichier = nomDeFichier;
        this.fuseau = fuseau;
    }

    void ecrire(VueEntree entree) {
        ouvrir().append(ligne(List.of(
                DATE.format(entree.survenuA().atZone(fuseau)),
                entree.auteur(),
                String.join(" ", entree.roles()),
                entree.acte(),
                entree.libelleActe(),
                entree.usager() == null ? "" : entree.usager(),
                entree.reussi() ? "accordé" : "refusé",
                Long.toString(entree.dureeMillisecondes()),
                entree.parLaPlateforme() ? "oui" : "non",
                entree.precision() == null ? "" : entree.precision())));
    }

    /** Termine le fichier — l'en-tête seul s'il n'y avait aucune entrée sur la période. */
    void terminer() {
        ouvrir().flush();
    }

    private PrintWriter ouvrir() {
        if (sortie == null) {
            reponse.setCharacterEncoding(StandardCharsets.UTF_8.name());
            reponse.setContentType("text/csv;charset=UTF-8");
            reponse.setHeader("Content-Disposition", "attachment; filename=\"" + nomDeFichier + "\"");
            try {
                sortie = reponse.getWriter();
            } catch (IOException echec) {
                throw new UncheckedIOException(echec);
            }
            sortie.append('﻿').append(ligne(COLONNES));
        }
        return sortie;
    }

    private static String ligne(List<String> valeurs) {
        return valeurs.stream().map(RedactionCsvDuJournal::cellule)
                .collect(Collectors.joining(String.valueOf(SEPARATEUR), "", "\r\n"));
    }

    static String cellule(String valeur) {
        String neutralisee = !valeur.isEmpty() && "=+-@\t\r".indexOf(valeur.charAt(0)) >= 0
                ? "'" + valeur : valeur;
        boolean aProteger = neutralisee.indexOf(SEPARATEUR) >= 0 || neutralisee.indexOf('"') >= 0
                || neutralisee.indexOf('\n') >= 0 || neutralisee.indexOf('\r') >= 0;
        return aProteger ? '"' + neutralisee.replace("\"", "\"\"") + '"' : neutralisee;
    }
}
