package ca.vinaitsolution.telesoin.domain.protocole;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Évaluation des règles d'alerte. <strong>Fonction pure</strong> : aucune entrée-sortie, aucun état,
 * aucune horloge lue directement — mêmes entrées, même résultat.
 *
 * <p>Cette pureté n'est pas une élégance gratuite. Elle permet de <em>rejouer</em> une nouvelle
 * version de protocole sur l'historique réel avant de l'activer, et donc de mesurer combien de faux
 * positifs elle aurait produits. C'est l'outil qui rend possibles les révisions de seuils à 4, 8 et
 * 12 semaines recommandées à l'Établissement — le point sur lequel se joue la survie d'un projet de
 * télésurveillance face à la fatigue d'alerte.
 */
public final class MoteurDeRegles {

    private MoteurDeRegles() {
    }

    /** Déclenchement retenu, avec le seuil effectivement appliqué — destiné à être recopié dans l'alerte. */
    public record Declenchement(RegleAlerte regle, NiveauAlerte niveau, Seuil seuilApplique,
                                int numeroVersionSeuils, String explication) {
    }

    /**
     * Réponse récente à un questionnaire, telle que le moteur la lit.
     *
     * <p>Aplatie en (questionnaire, question, valeur, instant) : le moteur n'a pas à connaître la
     * structure d'un questionnaire pour évaluer une condition sur une réponse, et il reste ainsi
     * une fonction pure de ses entrées.
     */
    public record ReponseObservee(String codeQuestionnaire, String codeQuestion, String valeur,
                                  Instant repondueA) {
    }

    /**
     * Historique d'un usager, borné par l'appelant à ce qui est nécessaire.
     *
     * <p>Il porte les mesures <em>et</em> les réponses : sans les secondes, aucune règle ne peut
     * combiner une grandeur physiologique et un symptôme déclaré, ce que la section 10.2 demande
     * expressément.
     */
    public record Historique(List<Mesure> mesures, List<ReponseObservee> reponses) {

        public Historique {
            mesures = mesures == null ? List.of() : List.copyOf(mesures);
            reponses = reponses == null ? List.of() : List.copyOf(reponses);
        }

        /** Historique de mesures seules — la forme la plus courante. */
        public Historique(List<Mesure> mesures) {
            this(mesures, List.of());
        }

        public static Historique vide() {
            return new Historique(List.of(), List.of());
        }

        /**
         * Une réponse déclenchante a-t-elle été donnée dans la fenêtre ?
         *
         * <p>La fenêtre se compte depuis la prise de la mesure, non depuis l'instant présent : une
         * mesure retransmise après trois jours de coupure doit s'évaluer avec ce que l'usager
         * déclarait <em>alors</em>, sans quoi le rapprochement n'a plus de sens clinique.
         */
        boolean aRepondu(String codeQuestionnaire, String codeQuestion, Set<String> valeurs,
                         Instant reference, Duration fenetre) {
            Instant debut = reference.minus(fenetre);
            return reponses.stream()
                    .filter(reponse -> reponse.codeQuestionnaire().equals(codeQuestionnaire))
                    .filter(reponse -> reponse.codeQuestion().equals(codeQuestion))
                    .filter(reponse -> !reponse.repondueA().isBefore(debut)
                            && !reponse.repondueA().isAfter(reference))
                    .anyMatch(reponse -> valeurs.contains(reponse.valeur()));
        }

        List<Mesure> entre(Parametre parametre, Instant debut, Instant fin) {
            return mesures.stream()
                    .filter(mesure -> mesure.parametre() == parametre)
                    .filter(mesure -> !mesure.priseA().isBefore(debut) && !mesure.priseA().isAfter(fin))
                    .sorted(Comparator.comparing(Mesure::priseA))
                    .toList();
        }
    }

    /**
     * Évalue les règles applicables à une mesure qui vient d'être enregistrée.
     *
     * <p>Le jeu de seuils fourni doit être <strong>celui qui était en vigueur à la date de prise de
     * la mesure</strong>, et non le jeu courant : une mesure retransmise après trois jours de
     * coupure s'évalue avec les seuils de l'époque.
     */
    public static List<Declenchement> evaluer(List<RegleAlerte> regles, Mesure mesure,
                                              JeuDeSeuils seuilsApplicables, Historique historique) {
        List<Declenchement> declenchements = new ArrayList<>();
        for (RegleAlerte regle : regles) {
            if (regle.parametre() != mesure.parametre() && !(regle instanceof RegleAlerte.Conjonction)) {
                continue;
            }
            evaluerUne(regle, mesure, seuilsApplicables, historique).ifPresent(declenchements::add);
        }
        return List.copyOf(declenchements);
    }

    /**
     * Évalue les règles d'absence de mesure sur les occurrences échues sans donnée.
     *
     * <p>Séparée de {@link #evaluer} parce qu'elle ne se déclenche pas sur un événement reçu mais sur
     * un événement <em>absent</em> — ce que seule la matérialisation des occurrences attendues
     * (décision d'architecture AD-04) rend détectable.
     */
    public static List<Declenchement> evaluerAbsences(List<RegleAlerte> regles,
                                                      List<MesureAttendue> occurrencesRecentes) {
        List<Declenchement> declenchements = new ArrayList<>();
        for (RegleAlerte regle : regles) {
            if (!(regle instanceof RegleAlerte.AbsenceDeMesure absence)) {
                continue;
            }
            long consecutives = compterNonPrisesConsecutives(occurrencesRecentes, absence.parametre());
            if (consecutives >= absence.occurrencesConsecutives()) {
                declenchements.add(new Declenchement(absence, absence.niveau(), null, 0,
                        "%d mesure(s) de %s attendue(s) et non prise(s) consécutivement"
                                .formatted(consecutives, absence.parametre().libelle().toLowerCase())));
            }
        }
        return List.copyOf(declenchements);
    }

    private static Optional<Declenchement> evaluerUne(RegleAlerte regle, Mesure mesure,
                                                      JeuDeSeuils seuils, Historique historique) {
        return switch (regle) {
            case RegleAlerte.HorsSeuil horsSeuil -> evaluerHorsSeuil(horsSeuil, mesure, seuils);
            case RegleAlerte.VariationSurFenetre variation -> evaluerVariation(variation, mesure, historique);
            case RegleAlerte.AbsenceDeMesure ignored -> Optional.empty(); // voir evaluerAbsences
            case RegleAlerte.Conjonction conjonction -> evaluerConjonction(conjonction, mesure, seuils, historique);
            case RegleAlerte.ReponseAuQuestionnaire surReponse ->
                    evaluerReponse(surReponse, mesure, seuils, historique);
        };
    }

    private static Optional<Declenchement> evaluerHorsSeuil(RegleAlerte.HorsSeuil regle, Mesure mesure,
                                                            JeuDeSeuils seuils) {
        Optional<Seuil> seuil = seuils.pour(regle.parametre());
        if (seuil.isEmpty() || !seuil.get().estDepasse(mesure.valeur())) {
            return Optional.empty();
        }
        String explication = "%s à %s %s, hors des bornes %s".formatted(
                regle.parametre().libelle(),
                lisible(mesure.valeur()),
                mesure.unite().symbole(),
                seuil.get().description());
        return Optional.of(new Declenchement(regle, regle.niveau(), seuil.get(),
                seuils.numeroVersion(), explication));
    }

    private static Optional<Declenchement> evaluerVariation(RegleAlerte.VariationSurFenetre regle,
                                                            Mesure mesure, Historique historique) {
        Instant debut = mesure.priseA().minus(regle.fenetre());
        List<Mesure> anterieures = historique.entre(regle.parametre(), debut, mesure.priseA());
        if (anterieures.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal variationMaximale = anterieures.stream()
                .map(anterieure -> mesure.valeur().subtract(anterieure.valeur()).abs())
                .max(Comparator.naturalOrder())
                .orElse(BigDecimal.ZERO);

        if (variationMaximale.compareTo(regle.deltaDeclencheur()) < 0) {
            return Optional.empty();
        }
        String explication = "Variation de %s %s en %d jour(s) sur %s".formatted(
                lisible(variationMaximale),
                mesure.unite().symbole(),
                regle.fenetre().toDays(),
                regle.parametre().libelle().toLowerCase());
        return Optional.of(new Declenchement(regle, regle.niveau(), null, 0, explication));
    }

    /**
     * Évalue une condition portant sur une réponse à un questionnaire.
     *
     * <p>Elle ne produit pas d'alerte à elle seule dans l'usage prévu — elle est une composante de
     * conjonction. Rien ne l'interdit pourtant : une réponse alarmante peut mériter une alerte
     * sans mesure associée, et le refuser obligerait à inventer une mesure factice pour l'exprimer.
     */
    private static Optional<Declenchement> evaluerReponse(RegleAlerte.ReponseAuQuestionnaire regle,
                                                          Mesure mesure, JeuDeSeuils seuils,
                                                          Historique historique) {
        if (!historique.aRepondu(regle.codeQuestionnaire(), regle.codeQuestion(),
                regle.valeursDeclenchantes(), mesure.priseA(), regle.fenetre())) {
            return Optional.empty();
        }

        Seuil seuilApplique = null;
        if (regle.exigeMesureHorsSeuil()) {
            Optional<Seuil> seuil = seuils.pour(regle.parametre());
            if (seuil.isEmpty() || !seuil.get().estDepasse(mesure.valeur())) {
                // C'est tout l'intérêt de la combinaison : un symptôme déclaré sur une mesure
                // normale n'est pas une décompensation, et en faire une alerte noierait celles
                // qui en sont.
                return Optional.empty();
            }
            seuilApplique = seuil.get();
        }

        String explication = regle.exigeMesureHorsSeuil()
                ? "%s à %s %s, hors des bornes %s, ET %s".formatted(regle.parametre().libelle(),
                        lisible(mesure.valeur()), mesure.unite().symbole(),
                        seuilApplique.description(), regle.description())
                : regle.description();

        return Optional.of(new Declenchement(regle, regle.niveau(), seuilApplique,
                seuils.numeroVersion(), explication));
    }

    private static Optional<Declenchement> evaluerConjonction(RegleAlerte.Conjonction regle, Mesure mesure,
                                                              JeuDeSeuils seuils, Historique historique) {
        List<Declenchement> composants = new ArrayList<>();
        for (RegleAlerte composante : regle.composantes()) {
            Optional<Declenchement> resultat = evaluerUne(composante, mesure, seuils, historique);
            if (resultat.isEmpty()) {
                return Optional.empty(); // conjonction : une composante muette suffit à tout éteindre
            }
            composants.add(resultat.get());
        }
        String explication = composants.stream()
                .map(Declenchement::explication)
                .reduce((gauche, droite) -> gauche + " ET " + droite)
                .orElseThrow();
        Seuil seuilRetenu = composants.stream()
                .map(Declenchement::seuilApplique)
                .filter(java.util.Objects::nonNull)
                .findFirst()
                .orElse(null);
        return Optional.of(new Declenchement(regle, regle.niveau(), seuilRetenu,
                seuils.numeroVersion(), explication));
    }

    /** Présentation destinée à l'intervenant : « 2.1 » plutôt que « 2.100 ». */
    private static String lisible(BigDecimal valeur) {
        return valeur.stripTrailingZeros().toPlainString();
    }

    private static long compterNonPrisesConsecutives(List<MesureAttendue> occurrences, Parametre parametre) {
        List<MesureAttendue> duParametre = occurrences.stream()
                .filter(occurrence -> occurrence.parametre() == parametre)
                .sorted(Comparator.comparing(MesureAttendue::echeance).reversed())
                .toList();

        long consecutives = 0;
        for (MesureAttendue occurrence : duParametre) {
            if (occurrence.statut() == StatutMesureAttendue.NON_PRISE) {
                consecutives++;
            } else if (occurrence.statut().estResolue()) {
                break; // une occurrence satisfaite interrompt la série
            }
        }
        return consecutives;
    }
}
