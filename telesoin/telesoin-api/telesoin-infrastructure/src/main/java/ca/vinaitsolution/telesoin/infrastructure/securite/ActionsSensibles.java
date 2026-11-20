package ca.vinaitsolution.telesoin.infrastructure.securite;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.util.AntPathMatcher;

/**
 * Les actions qui exigent une preuve d'identité récente (devis 18.9, 18.14; ADR-0025).
 *
 * <p>Trois familles : toute <strong>modification</strong> par la console d'administration de
 * l'établissement ou de l'exploitation (comptes, rôles, paramètres, modules, fournisseur
 * d'identités, destructions, fins de contrat), et toute <strong>sortie de données</strong> (export
 * de l'établissement, paquet de fin de contrat, journal, extractions, rapports en fichier). Une
 * session laissée ouverte sur un poste ne doit pas suffire à emporter un dossier ni à détruire.
 *
 * <p>Une quatrième famille est plus stricte : les <strong>actes de signature</strong> d'un document
 * clinique (signer, cosigner, approuver, refuser — ADR-0041). Chacun consomme la preuve d'identité qui
 * l'autorise : la suivante en exige une nouvelle, même dans la fenêtre de réauthentification. La
 * publication d'une règle de signature est une modification de configuration ordinaire.
 *
 * <p>Déclarées par adresse, en un seul endroit, plutôt qu'annotées une à une : une adresse ajoutée
 * sous {@code /api/administration} ou {@code /api/exploitation} est couverte d'office, sans que son
 * auteur ait à s'en souvenir.
 */
final class ActionsSensibles {

    private static final List<String> MODIFICATIONS = List.of("/api/administration/**", "/api/exploitation/**",
            "/api/signatures/regles");

    private static final List<String> ACTES_DE_SIGNATURE = List.of("/api/signatures/usagers/*/documents/*/*/*");

    private static final List<String> SORTIES_DE_DONNEES = List.of("/api/administration/donnees/export",
            "/api/exploitation/etablissements/*/fin-de-contrat/paquet", "/api/utilisation/journal/export",
            "/api/extraction/*.csv", "/api/extraction/*.xlsx", "/api/extraction/*.pdf", "/api/extraction/*.json",
            "/api/rapports/*/csv");

    private static final AntPathMatcher CORRESPONDANCE = new AntPathMatcher();

    private ActionsSensibles() {
    }

    static boolean concerne(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        boolean lecture = "GET".equals(requete.getMethod()) || "HEAD".equals(requete.getMethod())
                || "OPTIONS".equals(requete.getMethod());
        return (!lecture && correspond(MODIFICATIONS, chemin)) || correspond(SORTIES_DE_DONNEES, chemin)
                || estUnActeDeSignature(requete);
    }

    /** Un acte de signature : il exige une preuve d'identité qu'aucun autre acte n'a encore consommée. */
    static boolean estUnActeDeSignature(HttpServletRequest requete) {
        String chemin = requete.getRequestURI().substring(requete.getContextPath().length());
        return "POST".equals(requete.getMethod()) && correspond(ACTES_DE_SIGNATURE, chemin);
    }

    private static boolean correspond(List<String> motifs, String chemin) {
        return motifs.stream().anyMatch(motif -> CORRESPONDANCE.match(motif, chemin));
    }
}
