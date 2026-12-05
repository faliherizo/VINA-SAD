package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotJoursFeries;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerie;
import ca.vinaitsolution.telesoin.domain.plateforme.JourFerieDejaInscrit;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Devis 14.1 et 14.8 (ADR-0192) — l'exploitation tient la liste des jours fériés du contrat : ceux que les heures de
 * soutien et le préavis des travaux sautent. La liste vaut pour toute la plateforme, d'où sa place sous l'exploitation;
 * elle se prolonge d'une année à l'autre sans redéploiement.
 *
 * <p>Seul l'avenir s'administre ({@link JourFerie#exigerAVenir}). L'écran dit jusqu'à quand la liste porte, pour qu'on
 * la prolonge avant d'en sortir : au-delà, les délais se comptent comme si aucun jour n'était férié.
 */
public class GererLesJoursFeries {

    private final DepotJoursFeries depot;
    private final Clock horloge;

    /** @param horloge celle du fuseau de la plateforme : « aujourd'hui » est le jour du Québec */
    public GererLesJoursFeries(DepotJoursFeries depot, Clock horloge) {
        this.depot = depot;
        this.horloge = horloge;
    }

    /** @param libelleEnAnglais facultatif */
    public record Saisie(LocalDate jour, String libelle, String libelleEnAnglais) {
    }

    public record VueJourFerie(LocalDate jour, String libelle, String libelleEnAnglais, String inscritPar,
                               Instant inscritA, boolean retirable) {
    }

    /**
     * @param aujourdHui     le jour de la plateforme, à partir duquel tout s'administre
     * @param couvertJusquAu le dernier jour inscrit; vide si la liste l'est
     */
    public record VueDesJoursFeries(List<VueJourFerie> jours, LocalDate aujourdHui, LocalDate couvertJusquAu) {

        public VueDesJoursFeries {
            jours = List.copyOf(jours);
        }
    }

    public VueDesJoursFeries lister(ContexteAutorisation contexte) {
        exigerExploitation(contexte);
        LocalDate aujourdHui = LocalDate.now(horloge);
        List<JourFerie> tous = depot.tous();
        return new VueDesJoursFeries(tous.stream().map(jour -> versVue(jour, aujourdHui)).toList(), aujourdHui,
                tous.isEmpty() ? null : tous.getLast().jour());
    }

    @Journalise(ActeJournalise.INSCRIRE_UN_JOUR_FERIE)
    public VueJourFerie inscrire(ContexteAutorisation contexte, Saisie saisie) {
        exigerExploitation(contexte);
        LocalDate aujourdHui = LocalDate.now(horloge);
        JourFerie jour = JourFerie.inscrire(saisie.jour(), saisie.libelle(), saisie.libelleEnAnglais(),
                new JourFerie.Inscription(contexte.identifiantUtilisateur(), horloge.instant()), aujourdHui);
        if (depot.le(jour.jour()).isPresent()) {
            throw new JourFerieDejaInscrit(jour.jour());
        }
        depot.inscrire(jour);
        return versVue(jour, aujourdHui);
    }

    @Journalise(ActeJournalise.RETIRER_UN_JOUR_FERIE)
    public void retirer(ContexteAutorisation contexte, LocalDate jour) {
        exigerExploitation(contexte);
        JourFerie inscrit = depot.le(jour).orElseThrow(() -> new RessourceIntrouvable(
                "refus.application.plateforme.jour-ferie-introuvable", "Le {{jour}} n'est pas inscrit comme jour férié.",
                ParametreDeRefus.jour("jour", jour)));
        inscrit.exigerAVenir(LocalDate.now(horloge));
        depot.retirer(jour);
    }

    private static VueJourFerie versVue(JourFerie jour, LocalDate aujourdHui) {
        return new VueJourFerie(jour.jour(), jour.libelle(), jour.libelleEnAnglais(), jour.inscription().par(),
                jour.inscription().a(), jour.jour().isAfter(aujourdHui));
    }

    private static void exigerExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
    }
}
