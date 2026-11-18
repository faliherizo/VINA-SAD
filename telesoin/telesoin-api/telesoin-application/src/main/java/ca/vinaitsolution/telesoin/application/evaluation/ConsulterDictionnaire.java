package ca.vinaitsolution.telesoin.application.evaluation;

import ca.vinaitsolution.telesoin.domain.evaluation.JeuDeDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.util.Arrays;
import java.util.List;

/**
 * Dictionnaire des données extractibles (section 16 de l'avis).
 *
 * <p>Engendré depuis l'énumération des jeux de données, jamais rédigé séparément : un dictionnaire
 * tenu à part diverge des fichiers qu'il prétend décrire, et l'analyste s'en aperçoit trop tard.
 */
public class ConsulterDictionnaire {

    public record ColonneDecrite(String nom, String description, String type) {
    }

    public record JeuDecrit(String nom, String description, List<ColonneDecrite> colonnes) {
    }

    public List<JeuDecrit> executer(ContexteAutorisation contexte) {
        contexte.exigerPermission("rapports.donnees.extraire",
                Role.ROLE_TS_EXTRACTION, Role.ROLE_TS_PILOTAGE);

        return Arrays.stream(JeuDeDonnees.values())
                .map(jeu -> new JeuDecrit(jeu.nom(), jeu.description(),
                        jeu.colonnes().stream()
                                .map(colonne -> new ColonneDecrite(colonne.nom(),
                                        colonne.description(), colonne.type()))
                                .toList()))
                .toList();
    }
}
