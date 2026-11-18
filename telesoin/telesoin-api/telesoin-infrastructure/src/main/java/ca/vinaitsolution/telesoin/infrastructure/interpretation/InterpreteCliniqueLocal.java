package ca.vinaitsolution.telesoin.infrastructure.interpretation;

import ca.vinaitsolution.telesoin.domain.interpretation.DonneesAInterpreter;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpreteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.NiveauDePreoccupation;
import ca.vinaitsolution.telesoin.domain.interpretation.Observation;
import ca.vinaitsolution.telesoin.domain.interpretation.PisteClinique;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Rédacteur local : aucune donnée de santé ne sort du parc informatique.
 *
 * <p>C'est l'implémentation <strong>par défaut</strong>, et ce choix n'est pas un repli technique :
 * un établissement doit pouvoir offrir l'aide à l'interprétation sans qu'aucun renseignement de
 * santé ne transite par un tiers. Le rédacteur distant s'active par configuration, jamais
 * implicitement.
 *
 * <p>Il <em>décrit</em> et il <em>rapproche</em> ; il ne raisonne pas. Ses constats sont des comptes
 * et des écarts aux seuils publiés par le pilotage clinique ; ses pistes proviennent d'une
 * {@link AssociationConnue table déclarée}, ligne par ligne. Deux exécutions sur les mêmes données
 * produisent le même texte — ce qui le rend vérifiable, et ce qu'un modèle de langage ne garantit
 * pas.
 */
public class InterpreteCliniqueLocal implements InterpreteClinique {

    static final String SIGNATURE =
            "Règles locales VINA TÉLÉSOIN v1 — aucune donnée transmise hors du parc";

    /** En deçà, l'adhésion cesse d'être un détail et devient le premier sujet du prochain contact. */
    private static final int ADHESION_PREOCCUPANTE_POURCENT = 70;

    @Override
    public String signature() {
        return SIGNATURE;
    }

    @Override
    public boolean transmetHorsDuParc() {
        return false;
    }

    /**
     * Des comptes, des écarts aux seuils publiés et une table d'associations déclarée : rien n'est
     * appris ni inféré, ce n'est pas un système d'IA au sens de 10.26 (ADR-0020).
     */
    @Override
    public boolean estFondeSurUnModele() {
        return false;
    }

    @Override
    public SyntheseClinique.Redaction rediger(DonneesAInterpreter donnees) {
        Map<String, List<DonneesAInterpreter.PointObserve>> ecarts = ecartsParParametre(donnees);
        List<Observation> observations = new ArrayList<>();
        ecarts.forEach((parametre, points) -> observations.add(observationDEcart(parametre, points)));
        observationDAlertes(donnees).ifPresent(observations::add);
        observationDAdherence(donnees).ifPresent(observations::add);
        observationDeSymptomes(donnees).ifPresent(observations::add);

        NiveauDePreoccupation niveau = niveau(donnees, ecarts, observations);
        List<Recommandation> recommandations = recommandations(donnees, ecarts, niveau);
        return new SyntheseClinique.Redaction(niveau, resume(donnees, ecarts, niveau),
                resumePourLUsager(donnees, ecarts, niveau), observations, pistes(donnees, ecarts),
                recommandations, SIGNATURE);
    }

    private Map<String, List<DonneesAInterpreter.PointObserve>> ecartsParParametre(
            DonneesAInterpreter donnees) {
        return donnees.mesures().stream()
                .filter(DonneesAInterpreter.PointObserve::horsSeuil)
                .collect(Collectors.groupingBy(DonneesAInterpreter.PointObserve::parametre,
                        LinkedHashMap::new, Collectors.toList()));
    }

    private Observation observationDEcart(String parametre,
                                          List<DonneesAInterpreter.PointObserve> points) {
        String appui = points.stream()
                .limit(4)
                .map(point -> "%s %s le %s".formatted(point.valeur(), point.unite(),
                        point.priseA().toString().substring(0, 10)))
                .collect(Collectors.joining(" ; "));
        String seuil = points.get(0).seuilApplicable();
        return new Observation(parametre,
                "%d relevé(s) hors du seuil du protocole sur la période".formatted(points.size()),
                seuil == null ? appui : appui + " — seuil applicable : " + seuil);
    }

    private java.util.Optional<Observation> observationDAlertes(DonneesAInterpreter donnees) {
        if (donnees.alertes().isEmpty()) {
            return java.util.Optional.empty();
        }
        Map<String, Long> parNiveau = donnees.alertes().stream()
                .collect(Collectors.groupingBy(DonneesAInterpreter.AlerteObservee::niveau,
                        LinkedHashMap::new, Collectors.counting()));
        String comptes = parNiveau.entrySet().stream()
                .map(entree -> "%d %s".formatted(entree.getValue(),
                        entree.getKey().toLowerCase(Locale.FRENCH)))
                .collect(Collectors.joining(", "));
        String motifs = donnees.alertes().stream()
                .limit(3)
                .map(DonneesAInterpreter.AlerteObservee::motif)
                .collect(Collectors.joining(" ; "));
        return java.util.Optional.of(new Observation("Alertes du protocole",
                "%d alerte(s) sur la période (%s)".formatted(donnees.alertes().size(), comptes),
                motifs));
    }

    private java.util.Optional<Observation> observationDAdherence(DonneesAInterpreter donnees) {
        DonneesAInterpreter.AdherenceObservee adherence = donnees.adherence();
        if (adherence == null || adherence.attendues() == 0) {
            return java.util.Optional.empty();
        }
        int taux = adherence.satisfaites() * 100 / adherence.attendues();
        if (taux >= ADHESION_PREOCCUPANTE_POURCENT) {
            return java.util.Optional.empty();
        }
        // Les deux causes n'appellent pas la même suite : rappeler la personne, ou vérifier sa
        // passerelle. Les additionner en un seul « taux d'adhésion » effacerait la distinction.
        return java.util.Optional.of(new Observation("Adhésion au protocole",
                "%d occurrence(s) échues sur la période, %d satisfaites".formatted(
                        adherence.attendues(), adherence.satisfaites()),
                "%d jamais prises (adhésion), %d prises mais transmises hors fenêtre (connectivité)"
                        .formatted(adherence.nonPrises(), adherence.prisesNonTransmises())));
    }

    private java.util.Optional<Observation> observationDeSymptomes(DonneesAInterpreter donnees) {
        List<String> declares = reponsesAffirmatives(donnees);
        if (declares.isEmpty()) {
            return java.util.Optional.empty();
        }
        return java.util.Optional.of(new Observation("Réponses aux questionnaires",
                "%d réponse(s) affirmative(s) à des questions de symptômes".formatted(declares.size()),
                String.join(" ; ", declares.stream().limit(5).toList())));
    }

    /**
     * Questions auxquelles la personne a répondu par l'affirmative.
     *
     * <p>« oui », « souvent », « toujours » : le questionnaire du projet emploie ces trois formes,
     * et c'est le libellé de la question qui porte le sens clinique, non le code technique.
     */
    private List<String> reponsesAffirmatives(DonneesAInterpreter donnees) {
        List<String> declares = new ArrayList<>();
        for (DonneesAInterpreter.ReponseObservee reponse : donnees.reponses()) {
            for (DonneesAInterpreter.LigneDeReponse ligne : reponse.lignes()) {
                if (estAffirmative(ligne.reponse())) {
                    declares.add("%s → %s".formatted(ligne.question(), ligne.reponse()));
                }
            }
        }
        return declares;
    }

    private boolean estAffirmative(String reponse) {
        if (reponse == null) {
            return false;
        }
        String normalise = reponse.strip().toLowerCase(Locale.FRENCH);
        return normalise.equals("oui") || normalise.equals("souvent") || normalise.equals("toujours");
    }

    private NiveauDePreoccupation niveau(DonneesAInterpreter donnees,
                                         Map<String, List<DonneesAInterpreter.PointObserve>> ecarts,
                                         List<Observation> observations) {
        boolean alerteGrave = donnees.alertes().stream()
                .anyMatch(alerte -> "URGENTE".equals(alerte.niveau()) || "CRITIQUE".equals(alerte.niveau()));
        boolean ecartRepete = ecarts.values().stream().anyMatch(points -> points.size() >= 3);
        if (alerteGrave || ecartRepete) {
            return NiveauDePreoccupation.A_EVALUER_SANS_DELAI;
        }
        if (!ecarts.isEmpty() || !donnees.alertes().isEmpty()) {
            return NiveauDePreoccupation.A_EVALUER;
        }
        if (!observations.isEmpty()) {
            return NiveauDePreoccupation.A_SURVEILLER;
        }
        return NiveauDePreoccupation.RIEN_A_SIGNALER;
    }

    private List<PisteClinique> pistes(DonneesAInterpreter donnees,
                                       Map<String, List<DonneesAInterpreter.PointObserve>> ecarts) {
        List<String> symptomes = reponsesAffirmatives(donnees);
        List<PisteClinique> pistes = new ArrayList<>();
        for (AssociationConnue association : AssociationConnue.values()) {
            if (!ecarts.containsKey(association.parametre())) {
                continue;
            }
            boolean symptomeConcordant =
                    symptomes.stream().anyMatch(association::evoqueLeSymptome);
            if (!symptomeConcordant) {
                continue;
            }
            pistes.add(new PisteClinique(association.intitule(), association.raisonnement(),
                    PisteClinique.Certitude.FAIBLE, association.elementsAVerifier()));
        }
        return pistes;
    }

    private List<Recommandation> recommandations(
            DonneesAInterpreter donnees,
            Map<String, List<DonneesAInterpreter.PointObserve>> ecarts,
            NiveauDePreoccupation niveau) {
        List<Recommandation> recommandations = new ArrayList<>();
        if (niveau == NiveauDePreoccupation.A_EVALUER_SANS_DELAI) {
            recommandations.add(new Recommandation(
                    "Joindre la personne pour évaluation clinique",
                    Duration.ofHours(4),
                    "écarts répétés au seuil du protocole, ou alerte de niveau urgent sur la période"));
        } else if (niveau == NiveauDePreoccupation.A_EVALUER) {
            recommandations.add(new Recommandation(
                    "Reprendre les valeurs hors seuil au prochain contact",
                    Duration.ofHours(48),
                    "au moins un relevé hors du seuil publié pour " + String.join(", ", ecarts.keySet())));
        }
        DonneesAInterpreter.AdherenceObservee adherence = donnees.adherence();
        if (adherence != null && adherence.prisesNonTransmises() > 0) {
            recommandations.add(new Recommandation(
                    "Vérifier la passerelle et la couverture réseau du domicile",
                    Duration.ofDays(3),
                    "%d mesure(s) prises mais reçues hors de leur fenêtre"
                            .formatted(adherence.prisesNonTransmises())));
        }
        if (adherence != null && adherence.nonPrises() > 0) {
            recommandations.add(new Recommandation(
                    "Revoir avec la personne la routine de prise des mesures",
                    Duration.ofDays(5),
                    "%d occurrence(s) jamais prises sur la période".formatted(adherence.nonPrises())));
        }
        return recommandations;
    }

    private String resume(DonneesAInterpreter donnees,
                          Map<String, List<DonneesAInterpreter.PointObserve>> ecarts,
                          NiveauDePreoccupation niveau) {
        if (niveau == NiveauDePreoccupation.RIEN_A_SIGNALER) {
            return ("Sur %d jours, %d donnée(s) lue(s) : aucun relevé hors seuil, aucune alerte, "
                    + "aucune réponse de symptôme affirmative.")
                    .formatted(donnees.dureeEnJours(), donnees.nombreDeSources());
        }
        String parametres = ecarts.isEmpty() ? "aucun paramètre hors seuil"
                : "hors seuil : " + String.join(", ", ecarts.keySet());
        return ("Sur %d jours, %d donnée(s) lue(s) — %s, %d alerte(s) du protocole. "
                + "Lecture produite par application de règles, à confirmer par examen clinique.")
                .formatted(donnees.dureeEnJours(), donnees.nombreDeSources(), parametres,
                        donnees.alertes().size());
    }

    /**
     * Le même constat, dit à la personne concernée.
     *
     * <p>Ni « hors seuil », ni « alerte du protocole », ni le compte des données lues : ce
     * vocabulaire est juste entre soignants et inquiétant chez soi, où personne n'est là pour
     * l'expliquer. On dit ce qui a été regardé, ce qui en ressort, et qui l'a relu — le nom du
     * relecteur est ajouté par l'écran, puisqu'à cet instant la revue n'a pas encore eu lieu.
     *
     * <p>Le texte reste <strong>délibérément vague sur la cause</strong> : ce rédacteur applique
     * trois règles déclarées, il ne diagnostique pas. Lui faire dire « votre souffle s'est dégradé »
     * serait lui prêter une compétence qu'il n'a pas.
     */
    private String resumePourLUsager(DonneesAInterpreter donnees,
                                     Map<String, List<DonneesAInterpreter.PointObserve>> ecarts,
                                     NiveauDePreoccupation niveau) {
        if (niveau == NiveauDePreoccupation.RIEN_A_SIGNALER) {
            return ("Vos mesures des %d derniers jours ont été relues. Elles ressemblent à ce qui "
                    + "est attendu pour vous. Il n'y a rien de particulier à signaler.")
                    .formatted(donnees.dureeEnJours());
        }
        String debut = ecarts.isEmpty()
                ? "Vos réponses des %d derniers jours ont attiré l'attention de votre équipe."
                        .formatted(donnees.dureeEnJours())
                : "Quelques-unes de vos mesures des %d derniers jours s'écartent de ce qui est "
                        .formatted(donnees.dureeEnJours()) + "habituel pour vous.";
        return debut + " Une personne de votre équipe de soins les regarde et vous dira ce qu'elle "
                + "en pense. Vous n'avez rien à faire de particulier d'ici là.";
    }
}
