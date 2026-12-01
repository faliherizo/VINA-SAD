package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Une plage de travail qui commence un jour donné, en heures locales, avec ses pauses (critère 5.1 du
 * Devis, ADR-0033).
 *
 * <p>Une fin qui précède le début — ou qui est minuit — signifie que la plage <strong>chevauche
 * minuit</strong> et se termine le lendemain : le quart de nuit 22 h – 6 h appartient au jour où il
 * commence. Le début et la fin ne peuvent être égaux : un quart de 24 heures se saisit en deux, pour
 * qu'aucune saisie ambiguë (zéro ou vingt-quatre heures?) ne soit lue de travers.
 *
 * <p>Chaque pause tombe strictement à l'intérieur de la plage; une pause collée à un bord n'est qu'une
 * plage plus courte, et se saisit ainsi.
 */
public record PlageDuJour(LocalTime debut, LocalTime fin, List<Pause> pauses) {

    private static final int SECONDES_PAR_JOUR = 24 * 60 * 60;

    public PlageDuJour {
        if (debut == null || fin == null) {
            throw new RegleMetierViolee("refus.domaine.horaire.plage-horaire-heure-debut-heure-fin",
                    "Une plage horaire a une heure de début et une heure de fin.");
        }
        if (debut.equals(fin)) {
            throw new RegleMetierViolee("refus.domaine.horaire.plage-horaire-finit-autre-heure-celle-commence",
                    "Une plage horaire finit à une autre heure que celle où elle commence; "
                    + "un quart de 24 heures se saisit en deux plages.");
        }
        LocalTime depart = debut;
        pauses = pauses == null ? List.of()
                : pauses.stream().sorted(Comparator.comparingInt(pause -> ecart(depart, pause.debut()))).toList();
        exigerDesPausesInterieures(debut, fin, pauses);
    }

    /** Une plage sans pause. */
    public PlageDuJour(LocalTime debut, LocalTime fin) {
        this(debut, fin, List.of());
    }

    /** Vrai si la plage se termine le lendemain du jour où elle commence. */
    public boolean chevaucheMinuit() {
        return !fin.isAfter(debut);
    }

    /** Durée de la plage en secondes, pauses comprises, telle qu'on la lit sur une horloge murale. */
    public int dureeEnSecondes() {
        return ecart(debut, fin);
    }

    /**
     * Les périodes travaillées quand la plage commence à cette date, au fuseau donné : la plage privée de
     * ses pauses, en instants.
     *
     * <p>Les heures locales se convertissent une à une : la nuit du passage à l'heure normale, 22 h – 6 h
     * dure neuf heures; la nuit du passage à l'heure avancée, sept. Une heure locale qui n'existe pas est
     * reportée d'une heure; une part qui, ainsi convertie, ne finit plus après son début — de 2 h 30 à 3 h
     * la nuit du printemps — n'existe pas, et disparaît.
     */
    public List<Intervalle> travailLe(LocalDate date, ZoneId fuseau) {
        LocalDateTime depart = date.atTime(debut);
        List<Intervalle> periodes = new ArrayList<>();
        int curseur = 0;
        for (Pause pause : pauses) {
            ajouter(periodes, depart, curseur, ecart(debut, pause.debut()), fuseau);
            curseur = ecart(debut, pause.fin());
        }
        ajouter(periodes, depart, curseur, dureeEnSecondes(), fuseau);
        return List.copyOf(periodes);
    }

    private static void ajouter(List<Intervalle> periodes, LocalDateTime depart, int de, int a, ZoneId fuseau) {
        Intervalle.siNonVide(depart.plusSeconds(de).atZone(fuseau).toInstant(),
                depart.plusSeconds(a).atZone(fuseau).toInstant()).ifPresent(periodes::add);
    }

    /** Secondes de l'horloge murale pour aller de {@code de} à {@code a}, en passant minuit au besoin. */
    static int ecart(LocalTime de, LocalTime a) {
        int ecart = a.toSecondOfDay() - de.toSecondOfDay();
        return ecart > 0 ? ecart : ecart + SECONDES_PAR_JOUR;
    }

    private static void exigerDesPausesInterieures(LocalTime debut, LocalTime fin, List<Pause> pauses) {
        int duree = ecart(debut, fin);
        int finPrecedente = 0;
        for (Pause pause : pauses) {
            int depart = ecart(debut, pause.debut());
            int arrivee = ecart(debut, pause.fin());
            if (depart >= duree || arrivee >= duree || arrivee <= depart) {
                throw new RegleMetierViolee("refus.domaine.horaire.pause-tient-interieur-plage",
                        "La pause de {{pause}} à {{pause2}} ne tient pas à l'intérieur de la plage de {{debut}} à {{fin}}.",
                        ParametreDeRefus.texte("pause", String.valueOf(pause.debut())),
                        ParametreDeRefus.texte("pause2", String.valueOf(pause.fin())),
                        ParametreDeRefus.texte("debut", String.valueOf(debut)),
                        ParametreDeRefus.texte("fin", String.valueOf(fin)));
            }
            if (depart < finPrecedente) {
                throw new RegleMetierViolee("refus.domaine.horaire.deux-pauses-plage-chevauchent",
                        "Deux pauses de la plage de {{debut}} à {{fin}} se chevauchent.",
                        ParametreDeRefus.texte("debut", String.valueOf(debut)),
                        ParametreDeRefus.texte("fin", String.valueOf(fin)));
            }
            finPrecedente = arrivee;
        }
    }
}
