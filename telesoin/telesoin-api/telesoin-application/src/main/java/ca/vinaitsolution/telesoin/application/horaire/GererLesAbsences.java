package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.ReferentielsDesHoraires;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Absences des intervenants (critère 5.1 du Devis, ADR-0033) : chacun déclare et annule les siennes s'il
 * en a la permission; qui gère les horaires le fait pour les intervenants de ses équipes.
 *
 * <p>Les bornes se saisissent en heures locales de l'établissement et se convertissent à son fuseau : une
 * absence « du 8 mars 0 h au 9 mars 0 h » dure 23 heures la nuit du passage à l'heure avancée, et c'est
 * juste. Deux absences actives d'un même intervenant ne se chevauchent pas : la seconde serait
 * ambiguë — quel type, quel motif valent pour l'heure commune?
 */
public class GererLesAbsences {

    private final AccesAuxHoraires acces;

    public GererLesAbsences(SourcesDesHoraires sources) {
        this.acces = new AccesAuxHoraires(sources);
    }

    /** Une absence en heures locales; la fin est exclue (« jusqu'au 9 mars 0 h »). */
    public record CommandeAbsence(UUID type, LocalDateTime debut, LocalDateTime fin, String motif) {
    }

    /** Déclare une absence de la personne elle-même. */
    @Journalise(ActeJournalise.DECLARER_UNE_ABSENCE)
    public VuesDesHoraires.VueAbsence declarerMonAbsence(ContexteAutorisation contexte, CommandeAbsence commande) {
        AccesAuxHoraires.exigerLaDeclaration(contexte);
        return declarerPour(contexte, contexte.identifiantUtilisateur(), commande);
    }

    /** Déclare l'absence d'un intervenant de ses équipes. */
    @Journalise(ActeJournalise.DECLARER_UNE_ABSENCE)
    public VuesDesHoraires.VueAbsence declarer(ContexteAutorisation contexte, String intervenant,
                                               CommandeAbsence commande) {
        acces.exigerLaGestionDe(contexte, intervenant);
        return declarerPour(contexte, intervenant.strip(), commande);
    }

    /** Annule une absence, avec son motif : la sienne, ou celle d'un intervenant que l'on gère. */
    @Journalise(ActeJournalise.ANNULER_UNE_ABSENCE)
    public VuesDesHoraires.VueAbsence annuler(ContexteAutorisation contexte, String identifiant, String motif) {
        Absence absence = acces.sources().absences().absence(contexte, AccesAuxHoraires.cle(identifiant, "Absence"))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.horaire.absence-introuvable",
                        "Absence introuvable : {{identifiant}}",
                        ParametreDeRefus.texte("identifiant", String.valueOf(identifiant))));
        boolean laSienne = absence.intervenant().equals(contexte.identifiantUtilisateur())
                && AccesAuxHoraires.peutDeclarer(contexte);
        if (!laSienne) {
            acces.exigerLaGestionDe(contexte, absence.intervenant());
        }
        Absence annulee = absence.annuler(new Annulation(contexte.identifiantUtilisateur(),
                acces.horloge(contexte).instant(), motif));
        acces.sources().absences().enregistrer(annulee);
        return vue(contexte, annulee);
    }

    private VuesDesHoraires.VueAbsence declarerPour(ContexteAutorisation contexte, String intervenant,
                                                    CommandeAbsence commande) {
        if (commande == null || commande.debut() == null || commande.fin() == null) {
            throw new RegleMetierViolee("refus.application.horaire.absence-debut-fin",
                    "Une absence a un début et une fin.");
        }
        ValeurDeReferentiel type = acces.sources().referentiels().exigerActive(contexte.etablissement(),
                ReferentielsDesHoraires.TYPE_D_ABSENCE, commande.type());
        Clock horloge = acces.horloge(contexte);
        ZoneId fuseau = horloge.getZone();
        Intervalle periode = new Intervalle(commande.debut().atZone(fuseau).toInstant(),
                commande.fin().atZone(fuseau).toInstant());
        boolean chevauche = acces.sources().absences().sur(contexte, List.of(intervenant), periode).stream()
                .anyMatch(existante -> existante.estActive() && existante.periode().chevauche(periode));
        if (chevauche) {
            throw new RegleMetierViolee("refus.application.horaire.absence-declaree-couvre-deja-partie-periode-annulez",
                    "Une absence déclarée couvre déjà une partie de cette période : annulez-la ou "
                    + "choisissez d'autres heures.");
        }
        Absence absence = new Absence(acces.nouvelIdentifiant(), contexte.etablissement(), intervenant, type.id(),
                periode, commande.motif(), contexte.identifiantUtilisateur(), horloge.instant(), null);
        acces.sources().absences().enregistrer(absence);
        return vue(contexte, absence);
    }

    private VuesDesHoraires.VueAbsence vue(ContexteAutorisation contexte, Absence absence) {
        java.util.function.Function<IdentifiantValeur, ValeurDeReferentiel> types = acces.sources().referentiels()
                .resolveur(contexte.etablissement(), ReferentielsDesHoraires.TYPE_D_ABSENCE);
        return ConsulterLesHoraires.vueAbsence(absence, types, new MiseEnFormeDesHoraires(acces.fuseau(contexte),
                type -> types.apply(type).libelles().francais()));
    }
}
