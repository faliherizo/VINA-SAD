package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Rejoue un jeu de règles sur l'historique réel, sans rien écrire.
 *
 * <p>Décision d'architecture AD-16, et raison d'être de la pureté du moteur de règles décidée en
 * AD-07 : jusqu'ici, rien ne l'exploitait.
 *
 * <p>L'enjeu est concret. Un pilote qui abaisse un seuil découvre autrement le lendemain qu'il a
 * produit quarante alertes et perdu la confiance de son équipe. La <strong>fatigue d'alerte est le
 * premier facteur d'échec</strong> d'un projet de télésurveillance ; l'outil qui la prévient vaut
 * plus que l'éditeur lui-même.
 *
 * <p>Fonction pure : aucune alerte réelle n'est produite, aucune donnée n'est modifiée.
 */
public final class SimulationRegles {

    private SimulationRegles() {
    }

    public record DeclenchementSimule(IdentifiantUsager usager, NiveauAlerte niveau, String codeRegle,
                                      String explication, java.time.Instant quand) {
    }

    public record Resultat(int mesuresExaminees, int declenchements,
                           Map<NiveauAlerte, Integer> parNiveau, Map<String, Integer> parRegle,
                           int usagersConcernes, List<DeclenchementSimule> echantillon) {
    }

    /** Historique d'un usager : ses mesures et les seuils qui lui étaient applicables. */
    public record HistoriqueUsager(IdentifiantUsager usager, List<Mesure> mesures,
                                   JeuDeSeuils seuils) {
    }

    private static final int TAILLE_ECHANTILLON = 20;

    public static Resultat simuler(List<RegleAlerte> regles, List<HistoriqueUsager> historiques) {
        Map<NiveauAlerte, Integer> parNiveau = new EnumMap<>(NiveauAlerte.class);
        Map<String, Integer> parRegle = new java.util.LinkedHashMap<>();
        List<DeclenchementSimule> echantillon = new ArrayList<>();

        int mesuresExaminees = 0;
        int declenchements = 0;
        int usagersConcernes = 0;

        for (HistoriqueUsager historique : historiques) {
            boolean usagerTouche = false;
            MoteurDeRegles.Historique contexte = new MoteurDeRegles.Historique(historique.mesures());

            for (Mesure mesure : historique.mesures()) {
                mesuresExaminees++;
                for (MoteurDeRegles.Declenchement declenchement
                        : MoteurDeRegles.evaluer(regles, mesure, historique.seuils(), contexte)) {
                    declenchements++;
                    usagerTouche = true;
                    parNiveau.merge(declenchement.niveau(), 1, Integer::sum);
                    parRegle.merge(declenchement.regle().code(), 1, Integer::sum);

                    if (echantillon.size() < TAILLE_ECHANTILLON) {
                        echantillon.add(new DeclenchementSimule(historique.usager(),
                                declenchement.niveau(), declenchement.regle().code(),
                                declenchement.explication(), mesure.priseA()));
                    }
                }
            }
            if (usagerTouche) {
                usagersConcernes++;
            }
        }

        return new Resultat(mesuresExaminees, declenchements, Map.copyOf(parNiveau),
                Map.copyOf(parRegle), usagersConcernes, List.copyOf(echantillon));
    }
}
