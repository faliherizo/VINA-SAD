package ca.vinaitsolution.telesoin.domain.travaux;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Les règles d'admission d'une fenêtre de travaux (Devis 14.8 et 17.1; ADR-0187), écrites dans le code plutôt que
 * promises dans une politique :
 *
 * <ol>
 *   <li>des travaux s'annoncent avant leur début;</li>
 *   <li>hors urgence, l'avis précède les travaux d'au moins 20 jours ouvrables (essai et formation) ou 30
 *       (production) — Devis 14.8;</li>
 *   <li>une fenêtre exclue du calcul de disponibilité s'annonce au moins 7 jours civils à l'avance, et les fenêtres
 *       exclues d'un même environnement ne dépassent pas 4 heures par mois — Devis 17.1.</li>
 * </ol>
 *
 * <p>Le mois est celui du calendrier du fuseau de la plateforme; une fenêtre à cheval sur deux mois compte dans
 * chacun pour ce qui y tombe.
 */
public record PolitiqueDesTravaux(CalendrierOuvrable calendrier) {

    /** Devis 17.1 : une maintenance exclue du calcul s'annonce sept jours civils à l'avance. */
    public static final Duration PREAVIS_D_EXCLUSION = Duration.ofDays(7);

    /** Devis 17.1 : les maintenances exclues du calcul ne dépassent pas quatre heures par mois. */
    public static final Duration PLAFOND_MENSUEL = Duration.ofHours(4);

    /**
     * @throws RegleMetierViolee si les travaux commencent avant l'avis
     * @throws AvisTropTardif           si le préavis n'est pas respecté
     * @throws PlafondMensuelDepasse    si la fenêtre porte un mois au-delà de 4 heures exclues
     */
    public void exigerAdmissible(AnnonceDeTravaux annonce, Instant avis, List<FenetreDeTravaux> existantes) {
        PlageDeTravaux plage = annonce.plage();
        if (!plage.debut().isAfter(avis)) {
            throw new RegleMetierViolee("refus.domaine.travaux.debut-passe",
                    "Des travaux s'annoncent avant leur début.");
        }
        if (!annonce.regime().urgente()) {
            exigerLePreavis(annonce.environnement(), plage, avis);
        }
        if (annonce.regime().exclueDuCalcul()) {
            exigerLePreavisDExclusion(plage, avis);
            exigerLePlafond(annonce, existantes);
        }
    }

    /** Les fenêtres exclues du calcul de disponibilité, pour un environnement et un mois. */
    public ExclusionsDuMois exclusions(EnvironnementDesTravaux environnement, YearMonth mois,
                                       List<FenetreDeTravaux> fenetres) {
        return ExclusionsDuMois.calculer(environnement, mois, calendrier.fuseau(), fenetres);
    }

    private void exigerLePreavis(EnvironnementDesTravaux environnement, PlageDeTravaux plage, Instant avis) {
        int jours = environnement.joursOuvrablesDePreavis();
        LocalDate admis = calendrier.premierJourAdmis(LocalDate.ofInstant(avis, calendrier.fuseau()), jours);
        if (LocalDate.ofInstant(plage.debut(), calendrier.fuseau()).isBefore(admis)) {
            throw new AvisTropTardif(environnement, admis);
        }
    }

    private void exigerLePreavisDExclusion(PlageDeTravaux plage, Instant avis) {
        Instant admis = avis.plus(PREAVIS_D_EXCLUSION);
        if (plage.debut().isBefore(admis)) {
            throw new AvisTropTardif(LocalDate.ofInstant(admis, calendrier.fuseau()));
        }
    }

    private void exigerLePlafond(AnnonceDeTravaux annonce, List<FenetreDeTravaux> existantes) {
        PlageDeTravaux plage = annonce.plage();
        YearMonth premier = YearMonth.from(plage.debut().atZone(calendrier.fuseau()));
        YearMonth dernier = YearMonth.from(plage.fin().atZone(calendrier.fuseau()));
        for (YearMonth mois = premier; !mois.isAfter(dernier); mois = mois.plusMonths(1)) {
            long minutes = exclusions(annonce.environnement(), mois, existantes).minutesExclues()
                    + plage.minutesDans(mois, calendrier.fuseau());
            if (minutes > PLAFOND_MENSUEL.toMinutes()) {
                throw new PlafondMensuelDepasse(minutes, mois);
            }
        }
    }
}
