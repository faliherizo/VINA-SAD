package ca.vinaitsolution.telesoin.application.interpretation;

import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.interpretation.DepotSyntheses;
import ca.vinaitsolution.telesoin.domain.interpretation.Recommandation;
import ca.vinaitsolution.telesoin.domain.interpretation.SyntheseClinique;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/**
 * Convertit une suite proposée par une synthèse relue en tâche réelle.
 *
 * <p>C'est ici que l'aide à l'interprétation cesse d'être un texte et produit un effet. L'acte est
 * <strong>humain, unitaire et imputable</strong> : une personne soignante retient <em>une</em>
 * proposition, à son nom, comme elle en refuse d'autres — plutôt qu'un mécanisme qui ouvrirait
 * d'office toutes les suites d'une lecture validée. Une file de travail alimentée automatiquement
 * par un rédacteur cesse d'être lue au bout de trois semaines.
 *
 * <p>La tâche est dédoublonnée sur le couple synthèse-rang : deux soignants qui retiennent la même
 * proposition dans la même minute n'ouvrent qu'une tâche. Sans cela, la file gonflerait de doublons
 * qu'il faudrait ensuite refermer un à un.
 *
 * <p><strong>Portée</strong> (FONC-T01). À portée d'équipe, seules se retiennent les suites des
 * synthèses d'un usager qu'une équipe active de la personne suit.
 */
public class RetenirUneRecommandation {

    private static final String STATUER = "telesurveillance.interpretations.statuer";

    private final DepotSyntheses depotSyntheses;
    private final DepotEpisodesSuivi depotEpisodes;
    private final DepotTaches depotTaches;
    private final CyclesDeVie cycles;
    private final PorteeDuDossier portee;
    private final Clock horloge;

    /** Les dépôts du cas d'utilisation, regroupés pour que le constructeur reste lisible. */
    public record Depots(DepotSyntheses syntheses, DepotEpisodesSuivi episodes, DepotTaches taches) {
    }

    public RetenirUneRecommandation(Depots depots, CyclesDeVie cycles, PorteeDuDossier portee, Clock horloge) {
        this.cycles = cycles;
        this.depotSyntheses = depots.syntheses();
        this.depotEpisodes = depots.episodes();
        this.depotTaches = depots.taches();
        this.portee = portee;
        this.horloge = horloge;
    }

    public record Commande(UUID synthese, int rang) {
    }

    public record Resultat(String identifiantTache, String libelle, Instant echeance,
                           boolean dejaOuverte) {
    }

    @Journalise(ActeJournalise.OUVRIR_TACHE)
    public Resultat executer(ContexteAutorisation contexte, Commande commande) {
        contexte.exigerPermission("telesurveillance.interpretations.statuer", Role.ROLE_TS_INTERVENANT);

        SyntheseClinique synthese = depotSyntheses.parIdentifiant(contexte, commande.synthese())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.interpretation.synthese-introuvable",
                        "Synthèse introuvable."));
        contexte.exigerMemeEtablissement(synthese.etablissement());
        portee.exiger(contexte, STATUER, synthese.usager());

        Recommandation recommandation = synthese.recommandationARetenir(commande.rang());
        Instant maintenant = horloge.instant();

        UUID fait = UUID.nameUUIDFromBytes(
                ("synthese:" + synthese.identifiant() + ":" + commande.rang())
                        .getBytes(StandardCharsets.UTF_8));
        var dejaOuverte = depotTaches.ouverteFor(contexte, fait);
        if (dejaOuverte.isPresent()) {
            Tache existante = dejaOuverte.get();
            return new Resultat(existante.identifiant().toString(), existante.libelle(),
                    existante.echeance(), true);
        }

        EpisodeSuivi episode = depotEpisodes.episodeOuvertDe(contexte, synthese.usager())
                .orElseThrow(() -> new RegleMetierViolee("refus.application.interpretation.suivi-personne-clos-aucune-tache-peut-plus",
                        "Le suivi de cette personne est clos : aucune tâche ne peut plus y être "
                                + "ouverte."));

        Instant echeance = maintenant.plus(Duration.ofHours(recommandation.delaiEnHeures()));
        Tache tache = Tache.ouvrir(new Tache.Ouverture(
                synthese.usager(),
                synthese.etablissement(),
                recommandation.libelle(),
                echeance,
                // À défaut d'équipe responsable, la tâche revient à qui l'a retenue : c'est cette
                // personne qui a jugé la proposition pertinente, et personne d'autre ne l'attend.
                episode.equipeResponsable().isPresent() ? null : contexte.identifiantUtilisateur(),
                episode.equipeResponsable().orElse(null),
                OrigineTache.INTERPRETATION,
                fait,
                contexte.identifiantUtilisateur()),
                cycles.enVigueur(synthese.etablissement(), CycleDeVieDesTaches.OBJET), maintenant);
        depotTaches.enregistrer(tache);

        return new Resultat(tache.identifiant().toString(), tache.libelle(), echeance, false);
    }
}
