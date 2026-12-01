package ca.vinaitsolution.telesoin.domain.rappel;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * Quand un rappel peut être présenté, et combien de temps à l'avance.
 *
 * <p>Trois réglages, et trois seulement — chacun corrige une manière précise de perdre l'adhésion
 * d'un usager :
 *
 * <ul>
 *   <li><strong>Les heures de silence.</strong> Un rappel qui s'affiche à trois heures du matin ne
 *       fait pas prendre la mesure : il réveille. Douze heures en dur, comme jusqu'ici, suffisaient
 *       à produire exactement cela pour une mesure attendue au petit matin.</li>
 *   <li><strong>Le délai d'avance.</strong> Trop tôt, le rappel est oublié avant l'échéance ; trop
 *       tard, il ne laisse pas le temps de s'installer et de mesurer. Le bon délai dépend de la
 *       clientèle : quelques heures pour une personne autonome, une demi-journée en milieu de vie
 *       où le geste dépend d'un tiers.</li>
 *   <li><strong>Le délai de grâce.</strong> Passé l'échéance, le rappel cesse d'annoncer et se met
 *       à constater. Le garder trop longtemps le transforme en réprimande sur une mesure que la
 *       personne ne peut plus prendre.</li>
 * </ul>
 *
 * <p>Le réglage appartient à l'<strong>établissement</strong> et non au protocole : c'est une
 * décision d'organisation du service — les heures où quelqu'un peut répondre — et non une décision
 * clinique. Deux protocoles du même CIUSSS partagent donc le même silence nocturne.
 *
 * <p>Le fuseau est porté explicitement. Sans lui, « ne rien envoyer avant 8 h » se lirait en temps
 * universel et réveillerait les usagers à trois heures du matin, heure de l'Est — le défaut même
 * que ce réglage existe pour empêcher.
 *
 * <p><strong>Quel fuseau</strong> (DYN-05). Par défaut, celui de l'établissement — le même
 * calendrier que ses dates d'effet et ses échéances : un établissement de Vancouver ne doit pas
 * recevoir ses rappels à cinq heures du matin parce qu'un défaut supposait l'heure de l'Est. Le
 * pilotage peut toutefois <em>imposer</em> un fuseau propre aux rappels ({@code fuseauImpose}) :
 * c'est la surcharge explicite que portaient déjà les réglages enregistrés avant DYN-05, conservée
 * pour ne changer l'horaire d'aucun établissement qui l'avait fixé. Dans les deux cas,
 * {@code fuseau} est le fuseau effectif, celui dans lequel se lit la journée.
 */
public record ReglageDesRappels(
        IdentifiantEtablissement etablissement,
        LocalTime debutDeLaJournee,
        LocalTime finDeLaJournee,
        Duration avance,
        Duration grace,
        ZoneId fuseau,
        boolean fuseauImpose) {

    /** Au-delà, l'usager reçoit un rappel dont il ne se souviendra plus à l'échéance. */
    private static final Duration AVANCE_MAXIMALE = Duration.ofHours(24);

    /** Au-delà, ce n'est plus un rappel : c'est un reproche. */
    private static final Duration GRACE_MAXIMALE = Duration.ofHours(24);

    public ReglageDesRappels {
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.rappel.reglage-rappels-porte-toujours-etablissement",
                    "Un réglage de rappels porte toujours son établissement.");
        }
        if (debutDeLaJournee == null || finDeLaJournee == null) {
            throw new RegleMetierViolee("refus.domaine.rappel.heures-ouverture-fermeture-rappels-obligatoires",
                    "Les heures d'ouverture et de fermeture des rappels sont obligatoires.");
        }
        if (!debutDeLaJournee.isBefore(finDeLaJournee)) {
            throw new RegleMetierViolee("refus.domaine.rappel.journee-rappels-doit-commencer-avant-finir-ouvrirait",
                    "La journée de rappels doit commencer avant de finir : « {{debutDeLaJournee}} » à « {{finDeLaJournee}} » n'ouvrirait aucune plage.",
                    ParametreDeRefus.texte("debutDeLaJournee", String.valueOf(debutDeLaJournee)),
                    ParametreDeRefus.texte("finDeLaJournee", String.valueOf(finDeLaJournee)));
        }
        if (avance == null || avance.isNegative() || avance.isZero()) {
            throw new RegleMetierViolee("refus.domaine.rappel.delai-avance-doit-etre-strictement-positif",
                    "Le délai d'avance doit être strictement positif.");
        }
        if (avance.compareTo(AVANCE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.rappel.rappel-annonce-plus-heures-avance-oublie-avant",
                    "Un rappel annoncé plus de {{avanceMaximale}} heures à l'avance est oublié avant l'échéance.",
                    ParametreDeRefus.texte("avanceMaximale", String.valueOf(AVANCE_MAXIMALE.toHours())));
        }
        if (grace == null || grace.isNegative() || grace.isZero()) {
            throw new RegleMetierViolee("refus.domaine.rappel.delai-grace-doit-etre-strictement-positif",
                    "Le délai de grâce doit être strictement positif.");
        }
        if (grace.compareTo(GRACE_MAXIMALE) > 0) {
            throw new RegleMetierViolee("refus.domaine.rappel.rappel-maintenu-plus-heures-apres-echeance-devient",
                    "Un rappel maintenu plus de {{graceMaximale}} heures après l'échéance devient un reproche.",
                    ParametreDeRefus.texte("graceMaximale", String.valueOf(GRACE_MAXIMALE.toHours())));
        }
        if (fuseau == null) {
            throw new RegleMetierViolee("refus.domaine.rappel.fuseau-obligatoire-sans-lui-avant-8-h",
                    "Le fuseau est obligatoire : sans lui, « avant 8 h » se lirait en temps "
                            + "universel et réveillerait les usagers à trois heures du matin.");
        }
    }

    /** Un réglage dont le fuseau est nommé explicitement : il l'impose aux rappels. */
    public ReglageDesRappels(IdentifiantEtablissement etablissement, LocalTime debutDeLaJournee,
                             LocalTime finDeLaJournee, Duration avance, Duration grace,
                             ZoneId fuseau) {
        this(etablissement, debutDeLaJournee, finDeLaJournee, avance, grace, fuseau, true);
    }

    /**
     * Réglage retenu tant qu'un établissement n'en a pas fixé un.
     *
     * <p>Huit heures à vingt heures, quatre heures d'avance, six heures de grâce, au fuseau de
     * l'établissement. Ce ne sont pas des valeurs neutres : elles décrivent une journée de service
     * ordinaire, et il vaut mieux un défaut discutable et visible qu'une constante enfouie dans le
     * code, où personne ne sait qu'elle existe. Le fuseau, lui, n'est plus un défaut : c'est celui
     * que l'établissement a fixé (DYN-05), et non l'heure de l'Est supposée pour tous.
     */
    public static ReglageDesRappels parDefaut(IdentifiantEtablissement etablissement,
                                              ZoneId fuseauDeLEtablissement) {
        return new ReglageDesRappels(etablissement, LocalTime.of(8, 0), LocalTime.of(20, 0),
                Duration.ofHours(4), Duration.ofHours(6), fuseauDeLEtablissement, false);
    }

    /**
     * Ce rappel peut-il être présenté à cet instant ?
     *
     * <p>Trois conditions, dans cet ordre : l'échéance est-elle assez proche, n'est-elle pas trop
     * ancienne, et l'heure locale permet-elle de déranger quelqu'un.
     */
    public boolean autorise(Instant echeance, Instant maintenant) {
        if (echeance == null || maintenant == null) {
            return false;
        }
        if (maintenant.isBefore(echeance.minus(avance))) {
            return false;
        }
        if (maintenant.isAfter(echeance.plus(grace))) {
            return false;
        }
        return estDansLaJournee(maintenant);
    }

    /** L'heure locale de l'établissement tombe-t-elle dans la plage où l'on peut déranger ? */
    public boolean estDansLaJournee(Instant instant) {
        LocalTime heureLocale = ZonedDateTime.ofInstant(instant, fuseau).toLocalTime();
        return !heureLocale.isBefore(debutDeLaJournee) && !heureLocale.isAfter(finDeLaJournee);
    }

    public ReglageDesRappels avecHoraire(LocalTime debut, LocalTime fin) {
        return new ReglageDesRappels(etablissement, debut, fin, avance, grace, fuseau, fuseauImpose);
    }

    public ReglageDesRappels avecDelais(Duration nouvelleAvance, Duration nouvelleGrace) {
        return new ReglageDesRappels(etablissement, debutDeLaJournee, finDeLaJournee,
                nouvelleAvance, nouvelleGrace, fuseau, fuseauImpose);
    }
}
