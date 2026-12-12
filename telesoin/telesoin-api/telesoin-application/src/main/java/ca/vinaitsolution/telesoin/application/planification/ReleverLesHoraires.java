package ca.vinaitsolution.telesoin.application.planification;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.Fenetre;
import ca.vinaitsolution.telesoin.application.planification.ReleveDesHoraires.Pagination;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.planification.AutorisationDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.FenetreDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.HorairesPlanifies;
import ca.vinaitsolution.telesoin.domain.planification.PageDeReleve;
import ca.vinaitsolution.telesoin.domain.planification.TachesAssociees;
import ca.vinaitsolution.telesoin.domain.planification.TrancheDeRendezVous;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Le relevé quotidien des horaires (critère 17.6 du Devis, ajouté par l'addenda no 3; ADR-0231) : l'organisme
 * récupère automatiquement, au moins une fois par 24 heures, tous les rendez-vous en vigueur et planifiés de son
 * établissement — affectations, dates, heures, adresse des usagers et tâches associées —, pour les conserver chez lui
 * et les consulter si la solution est indisponible.
 *
 * <p><strong>Autorisation.</strong> Un relevé n'est permis à aucun rôle : il exige l'{@link AutorisationDeReleve}
 * que l'établissement accorde à un client nommé de l'API externe, et elle seule. Le relevé couvre l'établissement
 * entier — c'est sa raison d'être — et jamais un autre : les ports lisent dans l'établissement du contexte, la base
 * le cloisonne de nouveau (ADR-0090).
 *
 * <p><strong>Trace.</strong> Chaque page relevée est journalisée, avec son client, sa fenêtre et son volume.
 */
public class ReleverLesHoraires {

    /** Le nom du format publié, inscrit dans chaque relevé. */
    public static final String FORMAT = "telesoin.releve-des-horaires";
    /** La version du format : une rupture de contrat la fait passer à 2.0, et ouvre une nouvelle adresse. */
    public static final String VERSION = "1.0";

    private final SourcesDeLaPlanification sources;
    private final SourcesDuReleve releve;

    /**
     * Ce que lit le relevé, en plus des sources de la planification.
     *
     * @param fiches l'adresse de chaque usager, lue sur sa fiche
     */
    public record SourcesDuReleve(HorairesPlanifies horaires, TachesAssociees taches, DepotFichesUsager fiches,
                                  ReglagesDuReleve reglages) {

        public SourcesDuReleve {
            Objects.requireNonNull(horaires, "horaires");
            Objects.requireNonNull(taches, "taches");
            Objects.requireNonNull(fiches, "fiches");
            reglages = reglages == null ? ReglagesDuReleve.PAR_DEFAUT : reglages;
        }
    }

    /**
     * Ce que le client demande; tout est facultatif.
     *
     * @param du     le premier jour; par défaut, aujourd'hui moins les jours avant réglés
     * @param au     le dernier jour; par défaut, aujourd'hui plus les jours après réglés
     * @param page   le rang de la page, à partir de 0
     * @param taille les rendez-vous par page
     */
    public record DemandeDeReleve(LocalDate du, LocalDate au, Integer page, Integer taille) {

        public static final DemandeDeReleve ORDINAIRE = new DemandeDeReleve(null, null, null, null);
    }

    public ReleverLesHoraires(SourcesDeLaPlanification sources, SourcesDuReleve releve) {
        this.sources = sources;
        this.releve = releve;
    }

    @Journalise(ActeJournalise.RELEVER_LES_HORAIRES)
    public ReleveDesHoraires relever(ContexteAutorisation contexte, AutorisationDeReleve autorisation,
                                     DemandeDeReleve demande) {
        autorisation.exigerPour(contexte);
        Clock horloge = sources.calendrier().horlogeDe(contexte.etablissement());
        DemandeDeReleve lue = demande == null ? DemandeDeReleve.ORDINAIRE : demande;
        FenetreDeReleve fenetre = fenetre(LocalDate.now(horloge), lue);
        PageDeReleve page = new PageDeReleve(lue.page() == null ? 0 : lue.page(),
                lue.taille() == null ? releve.reglages().taille() : lue.taille());
        TrancheDeRendezVous tranche = releve.horaires().tranche(contexte, fenetre, page);
        MiseEnFormeDuReleve forme = MiseEnFormeDuReleve.pour(sources, releve, contexte, tranche);
        return new ReleveDesHoraires(FORMAT, VERSION, contexte.etablissement().code(), autorisation.client(),
                horloge.instant(), horloge.getZone().getId(), new Fenetre(fenetre.du().toString(),
                fenetre.au().toString()), Pagination.de(page, tranche.rendezVous().size(), tranche.total()),
                forme.vues(tranche.rendezVous(), horloge.getZone()));
    }

    private FenetreDeReleve fenetre(LocalDate aujourdHui, DemandeDeReleve demande) {
        FenetreDeReleve ordinaire = FenetreDeReleve.autourDe(aujourdHui, releve.reglages().joursAvant(),
                releve.reglages().joursApres());
        return new FenetreDeReleve(demande.du() == null ? ordinaire.du() : demande.du(),
                demande.au() == null ? ordinaire.au() : demande.au());
    }
}
