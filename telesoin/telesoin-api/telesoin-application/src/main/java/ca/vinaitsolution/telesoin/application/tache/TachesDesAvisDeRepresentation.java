package ca.vinaitsolution.telesoin.application.tache;

import ca.vinaitsolution.telesoin.application.cyclevie.CyclesDeVie;
import ca.vinaitsolution.telesoin.application.plateforme.TraductionDesLibelles;
import ca.vinaitsolution.telesoin.application.usager.AvisALEquipe;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.suivi.DepotEpisodesSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.tache.CycleDeVieDesTaches;
import ca.vinaitsolution.telesoin.domain.tache.DepotTaches;
import ca.vinaitsolution.telesoin.domain.tache.OrigineTache;
import ca.vinaitsolution.telesoin.domain.tache.Tache;
import java.time.Clock;
import java.util.Locale;

/**
 * L'avis de la représentation fait tâche (US-646, ADR-0263) — adaptateur, dans le module des tâches, du port que le
 * module « usager » déclare : confiée à l'équipe responsable de l'épisode ouvert, sinon à la
 * personne qui a désigné le représentant — une tâche sans porteur n'est pas faite. Dédupliquée sur son fait : le
 * traitement quotidien peut repasser sans doubler la tâche.
 */
public class TachesDesAvisDeRepresentation implements AvisALEquipe {

    static final String PREFIXE_DU_LIBELLE = "tache.representation.";

    private final DepotTaches taches;
    private final DepotEpisodesSuivi episodes;
    private final Regles regles;

    /** Le cycle de vie des tâches, leur libellé, et le calendrier qui date leur échéance. */
    public record Regles(CyclesDeVie cycles, TraductionDesLibelles libelles, CalendrierDesEtablissements calendrier) {
    }

    public TachesDesAvisDeRepresentation(DepotTaches taches, DepotEpisodesSuivi episodes, Regles regles) {
        this.taches = taches;
        this.episodes = episodes;
        this.regles = regles;
    }

    @Override
    public void aviser(ContexteAutorisation systeme, Avis avis) {
        if (taches.ouverteFor(systeme, avis.fait()).isPresent()) {
            return;
        }
        IdentifiantEquipe equipe = episodes.episodeOuvertDe(systeme, avis.usager())
                .flatMap(EpisodeSuivi::equipeResponsable).orElse(null);
        Clock horloge = regles.calendrier().horlogeDe(systeme.etablissement());
        String cle = PREFIXE_DU_LIBELLE + avis.nature().name().toLowerCase(Locale.ROOT).replace('_', '-');
        taches.enregistrer(Tache.ouvrir(new Tache.Ouverture(avis.usager(), systeme.etablissement(),
                        regles.libelles().traduire(cle).orElse(cle),
                        avis.echeance().atStartOfDay(horloge.getZone()).toInstant(),
                        equipe == null ? avis.porteurDeSecours() : null, equipe, OrigineTache.REPRESENTATION,
                        avis.fait(), systeme.identifiantUtilisateur()),
                regles.cycles().enVigueur(systeme.etablissement(), CycleDeVieDesTaches.OBJET), horloge.instant()));
    }
}
