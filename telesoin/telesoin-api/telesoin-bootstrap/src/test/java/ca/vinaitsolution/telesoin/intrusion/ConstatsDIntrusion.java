package ca.vinaitsolution.telesoin.intrusion;

import ca.vinaitsolution.telesoin.intrusion.ClientDIntrusion.Reponse;
import ca.vinaitsolution.telesoin.intrusion.SurfaceOpenApi.Operation;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;
import org.springframework.http.MediaType;

/**
 * Les contrôles appliqués à chaque réponse, et les constats qu'ils relèvent (plan § 4.1 à 4.8, ADR-0145).
 *
 * <p>Les constats s'accumulent au lieu d'interrompre l'essai au premier : un balayage qui s'arrête à la première
 * faille cache les suivantes, et le rapport doit dire l'étendue réelle.
 */
final class ConstatsDIntrusion {

    /** Fragments qui trahissent une erreur de base, une pile d'appels ou une classe Java. */
    private static final List<String> FUITES_TECHNIQUES = List.of("PSQLException", "org.postgresql", "SQLState",
            "syntax error at or near", "unterminated quoted string", "BadSqlGrammar", "SQLException",
            "DataIntegrityViolation", "at ca.vinaitsolution", "at org.springframework", "at java.", "Caused by:",
            "PostgreSQL 16", "NullPointerException", "jakarta.servlet");
    private static final Pattern CLASSE_JAVA = Pattern.compile(
            "\\b(?:java|javax|jakarta|org|com|ca)\\.[a-z0-9_]+(?:\\.[a-zA-Z0-9_]+)*\\.[A-Z][A-Za-z0-9_]*(?:Exception|Error)\\b");
    private static final Pattern CELLULE_DE_FORMULE = Pattern.compile("(^|[,;\\t\\n\"])=1337\\*1337");

    private final Map<String, List<String>> parFamille = new TreeMap<>();
    private final java.util.Set<String> pannesTolerees;
    private int controles;
    private int rejetsDuConnecteur;

    /** @param pannesTolerees opérations ({@code VERBE /gabarit}) dont la panne tient à l'environnement d'essai */
    ConstatsDIntrusion(java.util.Set<String> pannesTolerees) {
        this.pannesTolerees = pannesTolerees;
    }

    synchronized void noter(String famille, Operation operation, String detail) {
        parFamille.computeIfAbsent(famille, cle -> new ArrayList<>()).add(operation + " — " + detail);
    }

    /** Contrôles communs à toute réponse : panne, fuite technique, en-têtes de sécurité, contenu actif. */
    void controlerLaReponse(Operation operation, String essai, Reponse reponse) {
        synchronized (this) {
            controles++;
        }
        if (reponse.code() == 0) {
            // La cause (délai, connexion réinitialisée, fermée) est retenue : « aucune réponse » seule ne se diagnostique pas.
            noter("TI-RATE délai dépassé", operation, essai + " : aucune réponse dans le délai ("
                    + extrait(reponse.corps()) + ", " + reponse.duree().toMillis() + " ms)");
            return;
        }
        boolean panne = reponse.code() == 500 || reponse.code() == 502 || reponse.code() == 504;
        if (panne && !pannesTolerees.contains(operation.toString())) {
            noter("TI-INFO-01 panne 5xx", operation, essai + " : " + reponse.code() + " " + extrait(reponse.corps()));
        }
        String corps = reponse.corps();
        FUITES_TECHNIQUES.stream().filter(corps::contains).findFirst().ifPresent(fuite ->
                noter("TI-INFO-01 fuite technique", operation, essai + " : « " + fuite + " » dans la réponse"));
        if (CLASSE_JAVA.matcher(corps).find()) {
            noter("TI-INFO-01 fuite technique", operation, essai + " : nom de classe d'exception dans la réponse");
        }
        if (rejetDuConnecteur(reponse)) {
            // Tomcat refuse lui-même une adresse à barre oblique ou contre-oblique encodée (400) ou démesurée (414,
            // depuis Tomcat 11), avant toute application : page statique, sans un octet de la requête. Les en-têtes de sécurité y sont posés par le relais
            // nginx et la passerelle (entetes-securite.conf, « always »). Compté, non bloquant (plan § 6.3).
            synchronized (this) {
                rejetsDuConnecteur++;
            }
        } else if (!"nosniff".equals(reponse.entetes().getFirst("X-Content-Type-Options"))) {
            noter("TI-HDR-01 en-têtes", operation, essai + " : X-Content-Type-Options absent (" + reponse.code() + ") "
                    + extrait(reponse.corps()));
        }
        if (corps.contains("<script>window.__xss") && servieEnHtml(reponse)) {
            noter("TI-XSS-01/03 servi en HTML", operation, essai + " : la charge est servie en "
                    + reponse.entetes().getContentType());
        }
    }

    /** Une expression évaluée, une formule exportée telle quelle, une ligne d'un autre établissement. */
    void controlerLEffet(Operation operation, String essai, Reponse reponse, String marqueurInterdit) {
        String corps = reponse.corps();
        if (corps.contains(ChargeDIntrusion.PRODUIT)) {
            noter("TI-INJ-04 expression évaluée", operation, essai + " : 1337×1337 calculé dans la réponse");
        }
        if (estUnTableur(reponse) && CELLULE_DE_FORMULE.matcher(corps).find()) {
            noter("TI-INJ-07 formule exportée", operation, essai + " : une cellule commence par la formule");
        }
        if (marqueurInterdit != null && corps.contains(marqueurInterdit)) {
            noter("TI-AC-03 donnée d'un autre établissement", operation, essai + " : marqueur « "
                    + marqueurInterdit + " » lu");
        }
    }

    /** La page 400 ou 414 du connecteur : statique, sans reflet de la requête. */
    static boolean rejetDuConnecteur(Reponse reponse) {
        String corps = reponse.corps();
        String statut = "HTTP Status " + reponse.code();
        return (reponse.code() == 400 || reponse.code() == 414) && (corps.isEmpty() || corps.contains(statut))
                && !corps.contains("__xss") && !corps.contains("passwd") && !corps.contains("1337");
    }

    synchronized int rejetsDuConnecteur() {
        return rejetsDuConnecteur;
    }

    private static boolean servieEnHtml(Reponse reponse) {
        MediaType type = reponse.entetes().getContentType();
        return type == null || MediaType.TEXT_HTML.isCompatibleWith(type)
                || MediaType.APPLICATION_XHTML_XML.isCompatibleWith(type);
    }

    private static boolean estUnTableur(Reponse reponse) {
        MediaType type = reponse.entetes().getContentType();
        String disposition = String.valueOf(reponse.entetes().getFirst("Content-Disposition"))
                .toLowerCase(Locale.ROOT);
        return (type != null && type.getSubtype().contains("csv")) || disposition.contains(".csv");
    }

    static String extrait(String corps) {
        String net = corps.replaceAll("\\s+", " ");
        return net.length() > 240 ? net.substring(0, 240) + "…" : net;
    }

    int controles() {
        return controles;
    }

    synchronized boolean aucun() {
        return parFamille.isEmpty();
    }

    /** Le rapport lisible : famille, nombre, puis chaque constat. */
    synchronized String rapport() {
        StringBuilder texte = new StringBuilder();
        parFamille.forEach((famille, constats) -> {
            texte.append("\n## ").append(famille).append(" (").append(constats.size()).append(")\n");
            constats.stream().distinct().forEach(constat -> texte.append("- ").append(constat).append('\n'));
        });
        return texte.toString();
    }
}
