package ca.vinaitsolution.telesoin.application.rappel;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.rappel.DepotReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.rappel.ReglageDesRappels;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;

/**
 * Réglage des rappels d'un établissement.
 *
 * <p>Réservé au pilotage clinique : ce sont les heures où le service peut répondre, et le délai que
 * la clientèle supporte. Une intervenante n'a pas à décider seule que les rappels de son
 * établissement partiront désormais à six heures du matin.
 *
 * <p>Le réglage est lisible plus largement qu'il n'est modifiable. Une intervenante qui constate
 * qu'un usager ne reçoit rien doit pouvoir vérifier l'horaire avant de conclure à une panne — c'est
 * le premier réflexe, et le lui refuser produit un signalement inutile.
 */
public class ReglerLesRappels {

    private final DepotReglageDesRappels depot;
    private final HoraireDesRappels horaire;

    public ReglerLesRappels(DepotReglageDesRappels depot, HoraireDesRappels horaire) {
        this.depot = depot;
        this.horaire = horaire;
    }

    /**
     * Un {@code fuseau} vide ou absent signifie « celui de l'établissement » (DYN-05) : seul un
     * fuseau nommé est imposé aux rappels.
     */
    public record Commande(String debutDeLaJournee, String finDeLaJournee, int avanceEnMinutes,
                           int graceEnMinutes, String fuseau) {
    }

    /** {@code fuseau} est toujours le fuseau effectif; {@code fuseauImpose} dit s'il est propre aux rappels. */
    public record VueReglage(String debutDeLaJournee, String finDeLaJournee, int avanceEnMinutes,
                             int graceEnMinutes, String fuseau, boolean fuseauImpose,
                             boolean parDefaut) {
    }

    public VueReglage consulter(ContexteAutorisation contexte) {
        contexte.exigerPermission("telesurveillance.rappels.consulter",
                Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_INTERVENANT,
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_ADMINISTRATION);

        return depot.reglageDe(contexte)
                .map(reglage -> versVue(reglage, false))
                .orElseGet(() -> versVue(horaire.parDefaut(contexte), true));
    }

    @Journalise(ActeJournalise.CONFIGURER_PROTOCOLE)
    public VueReglage enregistrer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("telesurveillance.rappels.regler", Role.ROLE_TS_PILOTAGE, Role.ROLE_TS_ADMINISTRATION);

        boolean impose = commande.fuseau() != null && !commande.fuseau().isBlank();
        ReglageDesRappels reglage = new ReglageDesRappels(
                contexte.etablissement(),
                heure(commande.debutDeLaJournee(), "l'heure d'ouverture"),
                heure(commande.finDeLaJournee(), "l'heure de fermeture"),
                Duration.ofMinutes(commande.avanceEnMinutes()),
                Duration.ofMinutes(commande.graceEnMinutes()),
                impose ? fuseau(commande.fuseau()) : horaire.parDefaut(contexte).fuseau(),
                impose);

        depot.enregistrer(reglage);
        return versVue(reglage, false);
    }

    private static LocalTime heure(String valeur, String quoi) {
        try {
            return LocalTime.parse(valeur);
        } catch (DateTimeParseException | NullPointerException illisible) {
            throw new RegleMetierViolee("refus.application.rappel.format-attendu-hh-mm-convient",
                    "Format attendu pour {{quoi}} : HH:MM — « {{valeur}} » ne convient pas.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    private static ZoneId fuseau(String valeur) {
        try {
            return ZoneId.of(valeur);
        } catch (DateTimeException inconnu) {
            throw new RegleMetierViolee("refus.application.rappel.fuseau-inconnu-attendu-exemple-america-toronto",
                    "Fuseau inconnu : « {{valeur}} ». Attendu, par exemple, « America/Toronto ».",
                    ParametreDeRefus.texte("valeur", String.valueOf(valeur)));
        }
    }

    private static VueReglage versVue(ReglageDesRappels reglage, boolean parDefaut) {
        return new VueReglage(
                reglage.debutDeLaJournee().toString(),
                reglage.finDeLaJournee().toString(),
                (int) reglage.avance().toMinutes(),
                (int) reglage.grace().toMinutes(),
                reglage.fuseau().getId(),
                reglage.fuseauImpose(),
                parDefaut);
    }
}
